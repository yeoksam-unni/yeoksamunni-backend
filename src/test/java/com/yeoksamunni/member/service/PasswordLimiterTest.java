package com.yeoksamunni.member.service;

import com.yeoksamunni.common.exception.ApiException;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PasswordLimiterTest {

    private final AtomicLong now = new AtomicLong(1_000_000);
    private final PasswordLimiter limiter = new PasswordLimiter(now::get);

    @Test
    void 다섯_번_틀리면_막히고_10분_뒤에_풀린다() {
        for (int i = 0; i < 5; i++) limiter.take("a", "1.1.1.1");
        blocked("a", "1.1.1.1");
        now.addAndGet(10 * 60_000 - 1);
        blocked("a", "1.1.1.1");
        now.addAndGet(1);
        limiter.take("a", "1.1.1.1");
    }

    @Test
    void 남이_계속_틀려도_주인은_다른_IP에서_로그인할_수_있다() {
        for (int i = 0; i < 5; i++) limiter.take("a", "1.1.1.1");
        for (int i = 0; i < 500; i++) blocked("a", "1.1.1.1");
        limiter.take("a", "2.2.2.2");
    }

    @Test
    void IP를_바꿔_가며_시도해도_계정마다_50번까지() {
        for (int i = 0; i < 50; i++) limiter.take("a", "1.1.1." + i);
        blocked("a", "2.2.2.2");
        limiter.take("b", "2.2.2.2");
    }

    @Test
    void 계정을_바꿔_가며_시도해도_IP마다_50번까지() {
        for (int i = 0; i < 50; i++) limiter.take("a" + i, "1.1.1.1");
        blocked("b", "1.1.1.1");
        limiter.take("b", "2.2.2.2");
    }

    @Test
    void 맞은_로그인은_세지_않는다() {
        for (int i = 0; i < 200; i++) {
            limiter.take("a", "1.1.1.1");
            limiter.succeed("a", "1.1.1.1");
        }
        for (int i = 0; i < 5; i++) limiter.take("a", "1.1.1.1");
        blocked("a", "1.1.1.1");
    }

    @Test
    void 비밀번호를_새로_정하면_바로_풀린다() {
        for (int i = 0; i < 5; i++) limiter.take("a", "1.1.1.1");
        limiter.clear("a");
        limiter.take("a", "1.1.1.1");
    }

    @Test
    void 한꺼번에_보내도_다섯_번만_통과한다() {
        long passed = IntStream.range(0, 200).parallel().filter(i -> {
            try {
                limiter.take("a", "1.1.1.1");
                return true;
            } catch (ApiException e) {
                return false;
            }
        }).count();
        assertThat(passed).isEqualTo(5);
    }

    private void blocked(String account, String ip) {
        assertThatThrownBy(() -> limiter.take(account, ip)).isInstanceOfSatisfying(ApiException.class,
                e -> assertThat(e.getCode()).isEqualTo("PASSWORD_LIMIT"));
    }
}
