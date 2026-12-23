package com.yeoksamunni.credit;

import com.yeoksamunni.common.exception.AiEngineException;
import com.yeoksamunni.common.exception.ApiException;
import com.yeoksamunni.support.ApiTest;
import com.yeoksamunni.support.Together;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static com.yeoksamunni.credit.CreditFeature.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doReturn;

// 차감·환불·지급 (진짜 MySQL). 리포트 10, 챗봇 1, 문장 보기 2
class CreditServiceApiTest extends ApiTest {

    @Autowired
    CreditService credits;
    @MockitoSpyBean
    CreditPricing pricing;

    private long memberId;

    @BeforeEach
    void member() {
        jdbc.update("INSERT INTO member (email, password, nickname, gender) VALUES (?, 'x', '기림', 'F')", newEmail());
        memberId = jdbc.queryForObject("SELECT MAX(id) FROM member", Long.class);
        credits.grantSignup(memberId);
    }

    private int balance() {
        return credits.get(memberId).balance();
    }

    private int lines(String type) {
        return count("SELECT COUNT(*) FROM credit_ledger WHERE member_id = ? AND type = ?", memberId, type);
    }

    @Test
    void 동시에_스무_번_써도_잔액만큼만_통과하고_음수가_되지_않는다() throws Exception {
        AtomicInteger aiCalls = new AtomicInteger();

        List<String> results = Together.run(20, () -> {
            try {
                return credits.use(memberId, REPORT, null, () -> {
                    aiCalls.incrementAndGet();
                    return "ok";
                });
            } catch (ApiException e) {
                return e.getCode();
            }
        });

        assertThat(results).filteredOn("ok"::equals).hasSize(5);        // 50 / 10
        assertThat(results).filteredOn("CREDIT_SHORT"::equals).hasSize(15);
        assertThat(aiCalls).hasValue(5);
        assertThat(balance()).isZero();
        assertThat(lines("USE")).isEqualTo(5);
    }

    @Test
    void 차감과_환불이_동시에_섞여도_잔액이_맞는다() throws Exception {
        AtomicInteger turn = new AtomicInteger();
        Together.run(20, () -> {
            boolean fail = turn.getAndIncrement() % 2 == 0;
            try {
                return credits.use(memberId, CHAT, null, () -> {
                    if (fail) throw new AiEngineException(HttpStatus.SERVICE_UNAVAILABLE, "꺼짐");
                    return "ok";
                });
            } catch (AiEngineException e) {
                return "fail";
            }
        });
        assertThat(lines("USE")).isEqualTo(20);
        assertThat(lines("REFUND")).isEqualTo(10);
        assertThat(balance()).isEqualTo(40);
    }

    @Test
    void 같은_키를_동시에_보내면_한_번만_차감하고_AI도_한_번만_부른다() throws Exception {
        AtomicInteger aiCalls = new AtomicInteger();
        List<String> results = Together.run(20, () -> {
            try {
                return credits.use(memberId, REPORT, "key-1", () -> {
                    aiCalls.incrementAndGet();
                    return "ok";
                });
            } catch (ApiException e) {
                assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                return "conflict";
            }
        });
        assertThat(results).filteredOn("ok"::equals).hasSize(1);
        assertThat(aiCalls).hasValue(1);
        assertThat(balance()).isEqualTo(40);
    }

    @Test
    void AI가_실패하면_환불하고_같은_키로_다시_할_수_있다() {
        assertThatThrownBy(() -> credits.use(memberId, REPORT, "key-1", () -> {
            throw new AiEngineException(HttpStatus.SERVICE_UNAVAILABLE, "꺼짐");
        })).isInstanceOf(AiEngineException.class);
        assertThat(balance()).isEqualTo(50);
        assertThat(lines("REFUND")).isEqualTo(1);

        assertThat(credits.use(memberId, REPORT, "key-1", () -> "ok")).isEqualTo("ok");
        assertThat(balance()).isEqualTo(40);
        assertThat(lines("USE")).isEqualTo(2);
    }

    @Test
    void 준비된_문장이면_환불한다() {
        assertThat(credits.use(memberId, PURSUIT, null, () -> "fallback", "fallback"::equals)).isEqualTo("fallback");
        assertThat(balance()).isEqualTo(50);
    }

    @Test
    void 처리하다_멈춘_차감은_나중에_한_번만_환불한다() throws Exception {
        stop("key-1", 11);
        assertThat(balance()).isEqualTo(40);

        Together.run(5, () -> {
            credits.refundAbandoned();
            return null;
        });
        assertThat(balance()).isEqualTo(50);
        assertThat(lines("REFUND")).isEqualTo(1);
    }

    @Test
    void 멈춘_지_4분이_지난_키는_돌려주고_다시_차감한다() {
        stop("key-1", 3);
        assertThatThrownBy(() -> credits.use(memberId, REPORT, "key-1", () -> "ok"))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("REQUEST_IN_PROGRESS"));

        stop("key-2", 5);
        assertThat(balance()).isEqualTo(30);
        assertThat(credits.use(memberId, REPORT, "key-2", () -> "ok")).isEqualTo("ok");
        assertThat(balance()).isEqualTo(30);
        assertThat(lines("REFUND")).isEqualTo(1);
    }

    // 차감하고 AI를 기다리다 서버가 죽은 상태
    private void stop(String key, int minutesAgo) {
        credits.use(memberId, REPORT, key, () -> "ok");
        jdbc.update("UPDATE credit_use SET status = 'PROCESSING', updated_at = NOW() - INTERVAL ? MINUTE WHERE request_key = ?",
                minutesAgo, key);
    }

    // 10번(내 GMS 키)이 붙을 자리: 가격만 0으로 바꾸면 잔액이 없어도 쓸 수 있고 원장에 0으로 남음
    @Test
    void 가격이_0이면_잔액이_없어도_되고_원장에_이유가_남는다() {
        jdbc.update("DELETE FROM credit_ledger WHERE member_id = ?", memberId);
        doReturn(new CreditPricing.Price(0, "own-key")).when(pricing).priceOf(REPORT);

        assertThat(credits.use(memberId, REPORT, null, () -> "ok")).isEqualTo("ok");

        CreditEntry entry = credits.ledger(memberId, null).getFirst();
        assertThat(entry.type()).isEqualTo("USE");
        assertThat(entry.amount()).isZero();
        assertThat(entry.reason()).isEqualTo("own-key");
    }

    @Test
    void 기본_크레딧은_한_번만_준다() {
        credits.grantSignup(memberId);
        credits.grantMissing();
        assertThat(balance()).isEqualTo(50);

        jdbc.update("DELETE FROM credit_ledger WHERE member_id = ?", memberId);     // 크레딧이 생기기 전에 가입한 회원
        credits.grantMissing();
        credits.grantMissing();
        assertThat(balance()).isEqualTo(50);
    }
}
