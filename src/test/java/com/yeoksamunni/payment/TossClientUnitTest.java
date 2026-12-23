package com.yeoksamunni.payment;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// 테스트 키가 아니면 서버가 켜지지 않음 (빈을 만들 때 예외). 값은 모두 가짜
class TossClientUnitTest {

    @ParameterizedTest
    @CsvSource({
            "live_gck_FAKE, test_gsk_FAKE",
            "test_gck_FAKE, live_gsk_FAKE",
            "test_ck_FAKE, test_sk_FAKE",     // 구버전 결제창 키
            "test_gsk_FAKE, test_gck_FAKE",       // 서로 바꿔 넣음
            "test_gck_FAKE, ''",
            "'', test_gsk_FAKE"})
    void 테스트_키가_아니면_만들_수_없고_키는_문구에_나오지_않는다(String clientKey, String secretKey) {
        assertThatThrownBy(() -> new TossClient("http://localhost", clientKey, secretKey))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("TOSS_")
                .hasMessageNotContaining("FAKE");
    }

    @Test
    void 둘_다_비우면_켜지지만_결제는_꺼진다() {
        assertThat(new TossClient("http://localhost", "", "").enabled()).isFalse();
        assertThat(new TossClient("http://localhost", "test_gck_FAKE", "test_gsk_FAKE").enabled()).isTrue();
    }
}
