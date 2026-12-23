package com.yeoksamunni.payment;

import com.yeoksamunni.common.exception.ApiException;
import com.yeoksamunni.common.exception.BadRequestException;
import com.yeoksamunni.common.exception.NotFoundException;
import com.yeoksamunni.credit.CreditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;

// 크레딧 충전 (토스 테스트 결제)
// 토스를 기다리는 동안 DB 연결을 잡지 않도록 @Transactional을 붙이지 않음
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentDao paymentDao;
    private final PaymentProperties properties;
    private final TossClient tossClient;
    private final CreditService creditService;
    private final TransactionTemplate transaction;

    public List<PaymentProperties.Product> products() {
        return properties.products();
    }

    // 금액은 화면이 아니라 서버의 상품표에서 정함
    public OrderResponse order(Long memberId, boolean guest, String productCode) {
        if (guest) {
            throw new ApiException(HttpStatus.FORBIDDEN, "MEMBER_ONLY", "크레딧 충전은 가입하면 할 수 있어요");
        }
        checkEnabled();
        PaymentProperties.Product product = properties.products().stream()
                .filter(p -> p.code().equals(productCode)).findFirst()
                .orElseThrow(() -> new BadRequestException("없는 상품이에요"));

        PaymentOrder order = new PaymentOrder();
        order.setOrderId(UUID.randomUUID().toString());     // 로그인 없이 승인을 받으므로 추측할 수 없는 값
        order.setMemberId(memberId);
        order.setProductCode(product.code());
        order.setAmount(product.amount());
        order.setCredits(product.credits());
        paymentDao.insert(order);
        return new OrderResponse(order.getOrderId(), order.getAmount(), product.name(), tossClient.getClientKey(),
                UUID.randomUUID().toString());
    }

    // 결제창에서 돌아온 뒤 승인. 여러 번 불러도 한 번만 충전하고 지금 상태를 돌려줌
    // 카드사 앱을 거쳐 사파리로 돌아오면 로그인이 없어서, 로그인 대신 주문 번호와 결제 키를 토스에 확인받음.
    // 크레딧은 부른 사람이 아니라 항상 주문한 회원에게 들어감
    public PaymentResponse confirm(ConfirmRequest request) {
        checkEnabled();
        PaymentOrder order = find(request.orderId());
        if (order.getAmount() != request.amount()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "AMOUNT_MISMATCH", "결제 금액이 주문과 달라서 승인하지 않았어요. 돈은 빠져나가지 않아요.");
        }
        if ("READY".equals(order.getStatus()) && start(request)) {
            try {
                apply(order, tossClient.confirm(request.paymentKey(), order.getOrderId(), order.getAmount()));
            } catch (TossException e) {
                if (e.isRejected()) {
                    paymentDao.fail(order.getOrderId(), e.getCode(), e.getMessage());
                } else {
                    recheck(find(order.getOrderId()));      // 승인됐는지 모름. 실패로 단정하지 않고 토스에 물어봄
                }
            }
        } else {
            recheck(find(request.orderId()));
        }
        return PaymentResponse.from(find(request.orderId()));
    }

    // 내 주문 상태. 확인 중이면 토스에 다시 물어봄
    public PaymentResponse get(Long memberId, String orderId) {
        PaymentOrder order = find(orderId);
        if (!order.getMemberId().equals(memberId)) {
            throw new NotFoundException("주문을 찾을 수 없습니다");
        }
        recheck(order);
        return PaymentResponse.from(find(orderId));
    }

    @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
    public void recheckUnknown() {
        if (!tossClient.enabled()) {
            return;
        }
        for (PaymentOrder order : paymentDao.selectUnknown()) {
            try {
                recheck(order);
            } catch (RuntimeException e) {
                log.error("결제 재조회 실패: {}", order.getOrderId(), e);     // 나머지 주문은 계속 확인
            }
        }
    }

    // 결제창만 열고 끝내지 않은 주문 정리
    @Scheduled(cron = "0 20 * * * *")
    public void deleteOldReady() {
        paymentDao.deleteOldReady();
    }

    // 동시에 와도 1건만 토스 승인을 부름
    private boolean start(ConfirmRequest request) {
        try {
            return paymentDao.startConfirm(request.orderId(), request.paymentKey()) == 1;
        } catch (DuplicateKeyException e) {
            throw new BadRequestException("다른 주문에 쓴 결제예요");
        }
    }

    private void recheck(PaymentOrder order) {
        if (!"CONFIRMING".equals(order.getStatus()) || !tossClient.enabled()) {
            return;
        }
        try {
            apply(order, tossClient.find(order.getOrderId()));
        } catch (TossException e) {
            if (e.isRejected() && order.isExpired()) {
                paymentDao.fail(order.getOrderId(), e.getCode(), "결제가 완료되지 않았어요. 다시 결제해 주세요.");
            }   // 아니면 CONFIRMING으로 두고 다음에 다시 확인
        }
    }

    // 토스가 알려준 결제 상태를 주문에 반영
    private void apply(PaymentOrder order, TossPayment payment) {
        if (!order.getOrderId().equals(payment.orderId()) || order.getAmount() != payment.totalAmount()) {
            log.error("토스 응답이 주문과 다름: {}", order.getOrderId());
            return;
        }
        switch (payment.status()) {
            case "DONE" -> transaction.executeWithoutResult(status -> {
                if (paymentDao.complete(order.getOrderId()) == 1) {
                    creditService.charge(order.getMemberId(), order.getCredits(), order.getOrderId());
                }
            });
            case "ABORTED", "EXPIRED", "CANCELED", "PARTIAL_CANCELED" ->
                    paymentDao.fail(order.getOrderId(), payment.status(), "결제가 완료되지 않았어요. 다시 결제해 주세요.");
            default -> {
                if (order.isExpired()) {        // 토스의 결제 유효 시간(30분)이 지남
                    paymentDao.fail(order.getOrderId(), payment.status(), "결제 시간이 지났어요. 다시 결제해 주세요.");
                }
            }
        }
    }

    private PaymentOrder find(String orderId) {
        PaymentOrder order = paymentDao.select(orderId);
        if (order == null) {
            throw new NotFoundException("주문을 찾을 수 없습니다");
        }
        return order;
    }

    private void checkEnabled() {
        if (!tossClient.enabled()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "PAYMENT_DISABLED", "지금은 충전할 수 없어요. 테스트 결제 키가 설정되지 않았어요.");
        }
    }
}
