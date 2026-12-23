package com.yeoksamunni.auth;

import com.yeoksamunni.support.ApiTest;
import com.yeoksamunni.support.Browser;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// k6가 쓰는 인증 건너뛰기. 프로필이 없을 때 막히는 것은 SessionApiTest에서 확인
@ActiveProfiles("local")
class LocalBypassApiTest extends ApiTest {

    @Test
    void local_프로필에서는_메일_없이_가입할_수_있다() {
        Browser browser = browser();
        String email = newEmail();
        assertThat(browser.post("/api/auth/email/test-verify", Map.of("email", email)).status()).isEqualTo(204);
        assertThat(browser.post("/api/members/signup", signupForm()).body().path("email").asString()).isEqualTo(email);
    }
}
