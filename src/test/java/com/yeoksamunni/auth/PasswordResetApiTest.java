package com.yeoksamunni.auth;

import com.yeoksamunni.support.ApiTest;
import com.yeoksamunni.support.Browser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static com.yeoksamunni.auth.dto.EmailPurpose.PASSWORD_RESET;
import static org.assertj.core.api.Assertions.assertThat;

class PasswordResetApiTest extends ApiTest {

    private static final Map<String, String> NEW = Map.of("password", "newpassword99");

    private final String email = newEmail();
    private Browser before; // 비밀번호를 바꾸기 전에 로그인한 브라우저

    @BeforeEach
    void join() {
        before = browser();
        signup(before, email);
        skipCooldown(email);
    }

    @Test
    void 인증하면_비밀번호를_바꾸고_예전_로그인은_모두_끊긴다() {
        Browser browser = browser();
        verifyEmail(browser, email, PASSWORD_RESET);
        String verified = browser.sessionCookie();
        assertThat(browser.post("/api/members/password/reset", NEW).status()).isEqualTo(204);
        assertThat(browser.sessionCookie()).isNotEqualTo(verified);

        assertThat(before.get("/api/members/me").status()).isEqualTo(401);
        assertThat(browser.post("/api/members/login", loginForm(email, PASSWORD)).code()).isEqualTo("LOGIN_FAILED");
        assertThat(browser.post("/api/members/login", loginForm(email, "newpassword99")).status()).isEqualTo(200);
        assertThat(browser.get("/api/members/me").status()).isEqualTo(200);
    }

    @Test
    void 인증하지_않거나_이미_쓴_인증으로는_바꿀_수_없다() {
        Browser browser = browser();
        assertThat(browser.post("/api/members/password/reset", NEW).code()).isEqualTo("EMAIL_NOT_VERIFIED");

        verifyEmail(browser, email, PASSWORD_RESET);
        browser.post("/api/members/password/reset", NEW);
        assertThat(browser.post("/api/members/password/reset", NEW).code()).isEqualTo("EMAIL_NOT_VERIFIED");
    }

    @Test
    void 가입용_인증으로는_비밀번호를_바꿀_수_없다() {
        Browser browser = browser();
        verifyEmail(browser, newEmail(), com.yeoksamunni.auth.dto.EmailPurpose.SIGNUP);
        assertThat(browser.post("/api/members/password/reset", NEW).code()).isEqualTo("EMAIL_NOT_VERIFIED");
    }
}
