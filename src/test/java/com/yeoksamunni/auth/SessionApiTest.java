package com.yeoksamunni.auth;

import com.yeoksamunni.auth.controller.LocalEmailAuthController;
import com.yeoksamunni.support.ApiTest;
import com.yeoksamunni.support.Browser;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SessionApiTest extends ApiTest {

    @Autowired
    JdbcIndexedSessionRepository sessions;
    @Autowired
    ApplicationContext context;

    @Test
    void 쿠키는_14일_동안_남고_스크립트가_읽을_수_없다() {
        Browser.Result result = browser().post("/api/members/guest", null);
        assertThat(result.setCookies()).singleElement().asString()
                .startsWith("JSESSIONID=").contains("Max-Age=1209600", "HttpOnly", "SameSite=Lax").doesNotContain("Secure");
        assertThat(count("SELECT MAX_INACTIVE_INTERVAL FROM SPRING_SESSION")).isEqualTo(1209600);
    }

    @Test
    void 만료된_세션만_정리된다() {
        Browser old = browser();
        old.post("/api/members/guest", null);
        jdbc.update("UPDATE SPRING_SESSION SET EXPIRY_TIME = 1, LAST_ACCESS_TIME = 1");
        Browser now = browser();
        now.post("/api/members/guest", null);

        sessions.cleanUpExpiredSessions();
        assertThat(count("SELECT COUNT(*) FROM SPRING_SESSION")).isEqualTo(1);
        assertThat(old.get("/api/members/me").status()).isEqualTo(401);
        assertThat(now.get("/api/members/me").status()).isEqualTo(200);
    }

    @Test
    void 로그아웃하면_DB에서도_지워진다() {
        Browser browser = browser();
        browser.post("/api/members/guest", null);
        browser.post("/api/members/logout", null);
        assertThat(count("SELECT COUNT(*) FROM SPRING_SESSION")).isZero();
        assertThat(browser.get("/api/members/me").status()).isEqualTo(401);
    }

    // 이 테스트는 배포와 같이 프로필 없이 켜짐
    @Test
    void 기본_실행에는_인증_건너뛰기가_없다() {
        assertThat(context.getEnvironment().getActiveProfiles()).isEmpty();
        assertThat(context.getBeanProvider(LocalEmailAuthController.class).getIfAvailable()).isNull();
        assertThat(browser().post("/api/auth/email/test-verify", Map.of("email", newEmail())).status()).isEqualTo(404);
    }
}
