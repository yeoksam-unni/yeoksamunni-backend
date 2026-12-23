package com.yeoksamunni.member;

import com.yeoksamunni.support.ApiTest;
import com.yeoksamunni.support.Browser;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static com.yeoksamunni.auth.dto.EmailPurpose.PASSWORD_RESET;
import static org.assertj.core.api.Assertions.assertThat;

class LoginLimitApiTest extends ApiTest {

    @Test
    void 다섯_번_틀리면_맞는_비밀번호도_막히고_비밀번호를_새로_정하면_풀린다() {
        String email = newEmail();
        signup(browser(), email);
        for (int i = 0; i < 5; i++) assertThat(login(i % 2 == 0 ? email : email.toUpperCase(), "wrong" + i).code()).isEqualTo("LOGIN_FAILED");
        Browser.Result blocked = login(email, PASSWORD);
        assertThat(blocked.status()).isEqualTo(429);
        assertThat(blocked.code()).isEqualTo("PASSWORD_LIMIT");

        Browser me = browser();
        skipCooldown(email);
        verifyEmail(me, email, PASSWORD_RESET);
        assertThat(me.post("/api/members/password/reset", Map.of("password", "newpass1234")).status()).isEqualTo(204);
        assertThat(login(email, "newpass1234").status()).isEqualTo(200);
    }

    // 막히는 모습이 다르면 가입 여부가 드러남
    @Test
    void 없는_이메일도_똑같이_막힌다() {
        String email = newEmail();
        for (int i = 0; i < 5; i++) assertThat(login(email, PASSWORD).code()).isEqualTo("LOGIN_FAILED");
        assertThat(login(email, PASSWORD).code()).isEqualTo("PASSWORD_LIMIT");
    }

    @Test
    void 탈퇴_비밀번호도_다섯_번까지() {
        Browser me = browser();
        signup(me, newEmail());
        for (int i = 0; i < 5; i++) assertThat(withdraw(me, "wrong" + i).code()).isEqualTo("WRONG_PASSWORD");
        assertThat(withdraw(me, PASSWORD).code()).isEqualTo("PASSWORD_LIMIT");
        assertThat(me.get("/api/members/me").status()).isEqualTo(200);
    }

    private Browser.Result login(String email, String password) {
        return browser().post("/api/members/login", loginForm(email, password));
    }

    private static Browser.Result withdraw(Browser browser, String password) {
        return browser.post("/api/members/me/withdraw", Map.of("password", password));
    }
}
