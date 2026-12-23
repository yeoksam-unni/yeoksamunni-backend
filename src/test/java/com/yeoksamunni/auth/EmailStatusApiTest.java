package com.yeoksamunni.auth;

import com.yeoksamunni.auth.dto.EmailPurpose;
import com.yeoksamunni.support.ApiTest;
import com.yeoksamunni.support.Browser;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;

import static com.yeoksamunni.auth.dto.EmailPurpose.PASSWORD_RESET;
import static com.yeoksamunni.auth.dto.EmailPurpose.SIGNUP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class EmailStatusApiTest extends ApiTest {

    private final String email = newEmail();

    private final Map<String, Browser> browsers = new HashMap<>(); // 메일마다 보낸 브라우저가 다름

    private Browser of(String to) {
        return browsers.computeIfAbsent(to, key -> browser());
    }

    private void send(String to, EmailPurpose purpose) {
        assertThat(of(to).post("/api/auth/email/send", mail(to, purpose)).status()).isEqualTo(204);
    }

    // 메일(to)을 보낸 브라우저에서 확인
    private Browser.Result ask(String to) {
        return of(to).get("/api/auth/email/status");
    }

    private String status(String to) {
        return ask(to).body().path("status").asString();
    }

    private String recorded(String to) {
        return jdbc.queryForObject("SELECT send_status FROM email_verification WHERE email = ? ORDER BY id DESC LIMIT 1",
                String.class, to);
    }

    private void secondsPass(int seconds) {
        jdbc.update("UPDATE email_verification SET created_at = created_at - INTERVAL ? SECOND", seconds);
    }

    // 메일 서버가 고장 난 상황
    private void breakMail() {
        MailSendException broken = new MailSendException("고장");
        doThrow(broken).when(mailSender).sendCode(anyString(), any(), anyString());
        doThrow(broken).when(mailSender).sendAlreadyJoined(anyString());
        doThrow(broken).when(mailSender).checkConnection();
    }

    @Test
    void 보내는_동안은_PENDING이고_끝나면_SENT와_시각을_남긴다() {
        CountDownLatch sending = new CountDownLatch(1);
        doAnswer(call -> {
            sending.await();
            return null;
        }).when(mailSender).sendCode(anyString(), any(), anyString());

        send(email, SIGNUP); // 발송이 끝나지 않아도 응답은 바로 옴
        secondsPass(10);
        assertThat(status(email)).isEqualTo("PENDING");
        assertThat(count("SELECT COUNT(sent_at) FROM email_verification")).isZero();

        sending.countDown();
        waitDelivered();
        assertThat(status(email)).isEqualTo("SENT");
        assertThat(count("SELECT COUNT(sent_at) FROM email_verification")).isEqualTo(1);
    }

    @Test
    void 발송에_실패하면_FAILED이고_자동으로_다시_보내지_않는다() {
        breakMail();
        send(email, SIGNUP);
        waitDelivered();
        secondsPass(3);

        assertThat(status(email)).isEqualTo("FAILED");
        assertThat(count("SELECT COUNT(sent_at) FROM email_verification")).isZero();
        verify(mailSender, times(1)).sendCode(anyString(), any(), anyString());
    }

    @Test
    void 실패하면_1분을_기다리지_않고_다시_보낼_수_있지만_하루_횟수에는_들어간다() {
        breakMail();
        for (int i = 0; i < 5; i++) {
            send(email, SIGNUP);
            waitDelivered();
        }
        assertThat(browser().post("/api/auth/email/send", mail(email, SIGNUP)).status()).isEqualTo(429);
    }

    @Test
    void 비밀번호_찾기_상태로_가입_여부를_알_수_없다() {
        String nobody = newEmail();
        signup(browser(), email);
        skipCooldown(email);

        // 성공할 때
        checkSame(nobody, PASSWORD_RESET, "SENT");
        // 메일 서버가 고장 났을 때도 가입하지 않은 메일만 성공으로 나오면 안 됨
        breakMail();
        skipCooldown(email);
        skipCooldown(nobody);
        checkSame(nobody, PASSWORD_RESET, "FAILED");
    }

    @Test
    void 회원가입_상태로_가입_여부를_알_수_없다() {
        String nobody = newEmail();
        signup(browser(), email);
        skipCooldown(email);

        checkSame(nobody, SIGNUP, "SENT");
        breakMail();
        skipCooldown(email);
        skipCooldown(nobody);
        checkSame(nobody, SIGNUP, "FAILED");
    }

    // 가입된 메일(email)과 가입하지 않은 메일이 처음부터 끝까지 같은 응답인지
    private void checkSame(String nobody, EmailPurpose purpose, String result) {
        for (String to : new String[]{email, nobody}) {
            send(to, purpose);
            waitDelivered();
            assertThat(recorded(to)).isEqualTo(result);
            jdbc.update("UPDATE email_verification SET created_at = NOW()"); // 테스트가 느려도 3초 안인 상황으로
            assertThat(status(to)).as("처음 3초").isEqualTo("PENDING");
        }
        secondsPass(3);
        assertThat(ask(email).body()).isEqualTo(ask(nobody).body());
        assertThat(status(email)).isEqualTo(result);
    }

    @Test
    void 다른_세션에서는_볼_수_없고_보낸_적_없는_것과_같다() {
        send(email, SIGNUP);
        waitDelivered();
        secondsPass(3);
        long id = count("SELECT id FROM email_verification WHERE email = ?", email);
        assertThat(status(email)).isEqualTo("SENT");

        Browser other = browser();
        Browser.Result none = other.get("/api/auth/email/status");
        assertThat(none.status()).isEqualTo(200);
        assertThat(none.body().path("status").asString()).isEqualTo("NONE");
        assertThat(none.body().propertyNames()).isEqualTo(ask(email).body().propertyNames()).containsExactly("status");
        // 이메일이나 ID를 넣어도 무시함
        assertThat(other.get("/api/auth/email/status?email=" + email + "&purpose=SIGNUP&id=" + id + "&emailRequest=" + id).body())
                .isEqualTo(none.body());
        // 다른 세션이 자기 메일을 보내도 서로 섞이지 않음
        breakMail();
        String mine = newEmail();
        send(mine, SIGNUP);
        waitDelivered();
        secondsPass(3);
        assertThat(status(mine)).isEqualTo("FAILED");
        assertThat(status(email)).isEqualTo("SENT");
    }

    @Test
    void 가입하면_발송_기록이_세션에서_지워진다() {
        signup(of(email), email);
        assertThat(status(email)).isEqualTo("NONE");
    }

    @Test
    void 보내는_중에_서버가_꺼졌으면_1분_뒤_FAILED로_본다() {
        send(email, SIGNUP);
        waitDelivered();
        jdbc.update("UPDATE email_verification SET send_status = 'PENDING', created_at = NOW() - INTERVAL 61 SECOND");
        assertThat(status(email)).isEqualTo("FAILED");
        jdbc.update("DELETE FROM email_verification");
    }
}
