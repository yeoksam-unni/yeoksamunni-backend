package com.yeoksamunni.credit;

import com.yeoksamunni.common.exception.ApiException;
import com.yeoksamunni.common.exception.BadRequestException;
import com.yeoksamunni.common.exception.NotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;

// 크레딧 지급·차감·환불. 잔액은 따로 저장하지 않고 항상 credit_ledger의 합계
@Slf4j
@Service
public class CreditService {

    private static final int KEY_MAX = 64;      // credit_use.request_key 길이
    private static final int PAGE = 20;

    private final CreditDao creditDao;
    private final CreditPricing pricing;
    private final CreditProperties properties;
    private final TransactionTemplate transaction;

    public CreditService(CreditDao creditDao, CreditPricing pricing, CreditProperties properties,
                         PlatformTransactionManager transactionManager) {
        this.creditDao = creditDao;
        this.pricing = pricing;
        this.properties = properties;
        // 잠금을 얻은 뒤에 읽는 합계가 항상 최신이도록 별도 트랜잭션 + READ COMMITTED
        this.transaction = new TransactionTemplate(transactionManager);
        this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    /* ---------- AI 기능에 쓰기 ---------- */

    // 차감 → action(AI 호출) → 실패하면 환불. AI를 기다리는 동안 DB 연결과 잠금을 잡지 않음
    // requestKey: 같은 키로 다시 와도 한 번만 차감. 없으면(null) 매번 새로 차감
    public <T> T use(Long memberId, CreditFeature feature, String requestKey, Supplier<T> action) {
        return use(memberId, feature, requestKey, action, result -> false);
    }

    // refundIf: 예외는 아니지만 돈을 받으면 안 되는 결과 (AI가 준비된 문장으로 답한 경우 등)
    public <T> T use(Long memberId, CreditFeature feature, String requestKey, Supplier<T> action, Predicate<T> refundIf) {
        CreditUse use = charge(memberId, feature, requestKey);
        T result;
        try {
            result = action.get();
        } catch (RuntimeException e) {
            refundQuietly(use);
            throw e;
        }
        if (refundIf.test(result)) {
            refundQuietly(use);
        } else {
            finishQuietly(use);
        }
        return result;
    }

    // 회원 행을 잠그고 합계를 확인한 뒤 USE를 넣음. 같은 회원의 차감이 한 줄로 서서 동시에 와도 음수가 되지 않음
    private CreditUse charge(Long memberId, CreditFeature feature, String requestKey) {
        String key = requestKey == null || requestKey.isBlank() ? UUID.randomUUID().toString() : requestKey.strip();
        if (key.length() > KEY_MAX) {
            throw new BadRequestException("요청 키는 " + KEY_MAX + "자 이하로 보내주세요");
        }
        return transaction.execute(status -> {
            lock(memberId);
            CreditUse use = creditDao.selectUse(memberId, feature, key);
            if (use != null) {
                if ("DONE".equals(use.getStatus())) {
                    throw new ApiException(HttpStatus.CONFLICT, "REQUEST_ALREADY_DONE", "이미 처리한 요청이에요. 새로고침해서 확인해 주세요.");
                }
                if ("PROCESSING".equals(use.getStatus())) {
                    if (!use.isStuck()) {
                        throw new ApiException(HttpStatus.CONFLICT, "REQUEST_IN_PROGRESS", "앞에 보낸 요청을 처리하고 있어요. 잠시 후 확인해 주세요.");
                    }
                    refundLocked(use);      // 처리하다 서버가 죽은 요청. 돌려주고 새로 시작
                }
            }

            CreditPricing.Price price = pricing.priceOf(feature);
            if (price.cost() > 0 && creditDao.balance(memberId) < price.cost()) {
                throw new ApiException(HttpStatus.PAYMENT_REQUIRED, "CREDIT_SHORT",
                        "크레딧이 부족해요. 이 기능은 " + price.cost() + "크레딧이 필요해요.");
            }

            if (use == null) {
                use = new CreditUse();
                use.setMemberId(memberId);
                use.setFeature(feature);
                use.setRequestKey(key);
                use.setAttempt(1);
                use.setCost(price.cost());
                use.setReason(price.reason());
                creditDao.insertUse(use);       // use.id가 채워짐
            } else {
                use.setAttempt(use.getAttempt() + 1);
                use.setCost(price.cost());
                use.setReason(price.reason());
                creditDao.restartUse(use);
            }
            creditDao.insertLedger(memberId, "USE", -price.cost(), price.reason(), use.ref());
            return use;
        });
    }

    private void refund(CreditUse use) {
        transaction.executeWithoutResult(status -> {
            if (creditDao.lockMember(use.getMemberId()) != null) {      // AI를 기다리는 동안 탈퇴했으면 원장도 없음
                refundLocked(use);
            }
        });
    }

    // 항상 회원 행을 먼저 잠근 상태에서 부름 (차감과 잠그는 순서가 같아야 데드락이 없음)
    private void refundLocked(CreditUse use) {
        if (creditDao.endUse(use, "REFUNDED") == 1) {
            creditDao.insertLedger(use.getMemberId(), "REFUND", use.getCost(), use.getReason(), use.ref());
        }
    }

    // 환불이나 완료 표시에 실패해도 AI 결과(또는 원래 오류)를 가리지 않음. PROCESSING으로 남아서 refundAbandoned가 환불함
    private void refundQuietly(CreditUse use) {
        try {
            refund(use);
        } catch (RuntimeException e) {
            log.error("크레딧 환불 실패, 나중에 다시 시도: {}", use.ref(), e);
        }
    }

    private void finishQuietly(CreditUse use) {
        try {
            creditDao.endUse(use, "DONE");
        } catch (RuntimeException e) {
            log.error("크레딧 완료 표시 실패, 나중에 환불됨: {}", use.ref(), e);
        }
    }

    // 차감한 뒤 서버가 죽어서 10분 넘게 멈춘 것을 돌려줌
    @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
    public void refundAbandoned() {
        creditDao.selectAbandoned().forEach(this::refundQuietly);
    }

    /* ---------- 지급·충전 (부른 쪽의 트랜잭션에 같이 묶임) ---------- */

    public void grantSignup(Long memberId) {
        creditDao.insertLedger(memberId, "GRANT", properties.signup(), "signup", "signup:" + memberId);
    }

    public void grantGuest(Long memberId) {
        creditDao.insertLedger(memberId, "GRANT", properties.guest(), "guest", "guest:" + memberId);
    }

    public void charge(Long memberId, int credits, String orderId) {
        creditDao.insertLedger(memberId, "CHARGE", credits, "payment", "order:" + orderId);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void grantMissing() {
        int count = creditDao.grantMissing(properties.signup(), properties.guest());
        if (count > 0) {
            log.info("기존 회원 {}명에게 기본 크레딧 지급", count);
        }
    }

    /* ---------- 조회 ---------- */

    public CreditResponse get(Long memberId) {
        return new CreditResponse(creditDao.balance(memberId), properties.costs());
    }

    // before: 이 id보다 오래된 내역 (없으면 최신부터)
    public List<CreditEntry> ledger(Long memberId, Long before) {
        return creditDao.selectLedger(memberId, before, PAGE);
    }

    private void lock(Long memberId) {
        if (creditDao.lockMember(memberId) == null) {
            throw new NotFoundException("회원을 찾을 수 없습니다");
        }
    }
}
