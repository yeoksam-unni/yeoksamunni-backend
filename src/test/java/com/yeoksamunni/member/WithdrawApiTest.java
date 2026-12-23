package com.yeoksamunni.member;

import com.yeoksamunni.support.ApiTest;
import com.yeoksamunni.support.Browser;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class WithdrawApiTest extends ApiTest {

    private static final String WITHDRAW = "/api/members/me/withdraw";

    @Test
    void 탈퇴하면_회원과_기록이_모두_지워지고_다른_사람_것은_남는다() {
        String email = newEmail();
        Browser me = browser();
        signup(me, email);
        Browser phone = browser(); // 다른 기기
        assertThat(phone.post("/api/members/login", loginForm(email, PASSWORD)).status()).isEqualTo(200);
        Browser other = browser();
        signup(other, newEmail());

        long id = jdbc.queryForObject("SELECT id FROM member WHERE email = ?", Long.class, email);
        jdbc.update("INSERT INTO report (member_id, budget) VALUES (?, 'VALUE')", id);
        long myPost = write(me, "내 글");
        long otherPost = write(other, "남의 글");
        assertThat(me.post("/api/posts/" + otherPost + "/comments", Map.of("content", "내 댓글")).status()).isLessThan(300);
        assertThat(other.post("/api/posts/" + myPost + "/comments", Map.of("content", "남의 댓글")).status()).isLessThan(300);

        assertThat(me.post(WITHDRAW, Map.of("password", PASSWORD)).status()).isEqualTo(204);

        assertThat(count("SELECT COUNT(*) FROM member WHERE email = ?", email)).isZero();
        assertThat(count("SELECT COUNT(*) FROM report WHERE member_id = ?", id)).isZero();
        assertThat(count("SELECT COUNT(*) FROM post_comment")).isZero();
        assertThat(count("SELECT COUNT(*) FROM post")).isEqualTo(1);
        assertThat(count("SELECT COUNT(*) FROM email_verification WHERE email = ?", email)).isZero();
        assertThat(count("SELECT COUNT(*) FROM SPRING_SESSION")).isEqualTo(1); // 남은 건 다른 회원의 세션뿐

        assertThat(me.get("/api/members/me").status()).isEqualTo(401);
        assertThat(phone.get("/api/members/me").status()).isEqualTo(401);
        assertThat(other.get("/api/members/me").status()).isEqualTo(200);
        assertThat(browser().post("/api/members/login", loginForm(email, PASSWORD)).code()).isEqualTo("LOGIN_FAILED");

        skipCooldown(email); // 같은 메일로 다시 가입할 수 있음
        assertThat(signup(browser(), email).status()).isEqualTo(201);
    }

    @Test
    void 비밀번호가_틀리면_탈퇴되지_않고_로그인도_유지된다() {
        Browser me = browser();
        signup(me, newEmail());
        assertThat(me.post(WITHDRAW, Map.of("password", "wrong-password")).code()).isEqualTo("WRONG_PASSWORD");
        assertThat(me.post(WITHDRAW, Map.of("password", "")).code()).isEqualTo("INVALID_INPUT");
        assertThat(me.get("/api/members/me").status()).isEqualTo(200);
    }

    @Test
    void 로그인하지_않았거나_게스트면_탈퇴할_수_없다() {
        assertThat(browser().post(WITHDRAW, Map.of("password", PASSWORD)).status()).isEqualTo(401);
        Browser guest = browser();
        guest.post("/api/members/guest", null);
        assertThat(guest.post(WITHDRAW, Map.of("password", PASSWORD)).code()).isEqualTo("MEMBER_ONLY");
        assertThat(guest.get("/api/members/me").status()).isEqualTo(200);
    }

    private long write(Browser browser, String title) {
        assertThat(browser.post("/api/posts", Map.of("title", title, "content", "내용")).status()).isEqualTo(201);
        return jdbc.queryForObject("SELECT MAX(id) FROM post WHERE title = ?", Long.class, title);
    }
}
