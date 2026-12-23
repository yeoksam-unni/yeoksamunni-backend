package com.yeoksamunni.auth;

import com.yeoksamunni.support.ApiTest;
import com.yeoksamunni.support.Browser;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import static com.yeoksamunni.auth.dto.EmailPurpose.PASSWORD_RESET;
import static com.yeoksamunni.auth.dto.EmailPurpose.SIGNUP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmailAuthApiTest extends ApiTest {

    private final String email = newEmail();

    private String wrongCode() {
        return codes.get(email).equals("000000") ? "000001" : "000000";
    }

    private Browser.Result send(String to) {
        Browser.Result result = browser().post("/api/auth/email/send", mail(to, SIGNUP));
        waitDelivered();
        return result;
    }

    @Test
    void 대소문자가_달라도_같은_메일로_본다() {
        send(email);
        assertThat(send(email.toUpperCase()).status()).isEqualTo(429);
    }

    @Test
    void 인증한_메일로_가입하고_바로_로그인된다() {
        Browser browser = browser();
        Browser.Result joined = signup(browser, email);

        assertThat(joined.status()).isEqualTo(201);
        assertThat(joined.body().path("email").asString()).isEqualTo(email);
        assertThat(browser.get("/api/members/me").status()).isEqualTo(200);
        assertThat(browser().post("/api/members/login", loginForm(email, PASSWORD)).status()).isEqualTo(200);
    }

    @Test
    void 인증하지_않으면_가입할_수_없다() {
        assertThat(browser().post("/api/members/signup", signupForm()).code()).isEqualTo("EMAIL_NOT_VERIFIED");
    }

    @Test
    void 전화번호가_없거나_틀리면_가입할_수_없고_응답에도_나오지_않는다() {
        Browser browser = browser();
        verifyEmail(browser, email, SIGNUP);
        for (String phone : new String[]{"", "010-1234", "02-123-4567", "010-1234-56789"}) {
            Map<String, Object> form = new HashMap<>(signupForm());
            form.put("phone", phone);
            assertThat(browser.post("/api/members/signup", form).code()).as(phone).isEqualTo("INVALID_INPUT");
        }
        Map<String, Object> missing = new HashMap<>(signupForm());
        missing.remove("phone");
        assertThat(browser.post("/api/members/signup", missing).code()).isEqualTo("INVALID_INPUT");
        assertThat(count("SELECT COUNT(*) FROM member")).isZero();

        Browser.Result joined = browser.post("/api/members/signup", signupForm());
        assertThat(joined.status()).isEqualTo(201);
        assertThat(joined.body().has("phone")).isFalse();
        assertThat(jdbc.queryForObject("SELECT phone FROM member WHERE email = ?", String.class, email)).isEqualTo("01012345678");
    }

    @Test
    void 인증은_한_번만_쓸_수_있다() {
        Browser browser = browser();
        signup(browser, email);
        assertThat(browser.post("/api/members/signup", signupForm()).code()).isEqualTo("EMAIL_NOT_VERIFIED");
        assertThat(browser.post("/api/auth/email/verify", code(email, SIGNUP, codes.get(email))).code())
                .isEqualTo("CODE_DISCARDED");
    }

    @Test
    void 코드는_해시로만_저장된다() {
        send(email);
        assertThat(jdbc.queryForObject("SELECT code_hash FROM email_verification WHERE email = ?", String.class, email))
                .startsWith("$2").doesNotContain(codes.get(email));
    }

    @Test
    void 십분이_지난_코드는_쓸_수_없다() {
        send(email);
        assertThat(count("SELECT TIMESTAMPDIFF(MINUTE, created_at, expires_at) FROM email_verification WHERE email = ?", email))
                .isEqualTo(10);
        jdbc.update("UPDATE email_verification SET expires_at = NOW() - INTERVAL 1 SECOND WHERE email = ?", email);

        assertThat(browser().post("/api/auth/email/verify", code(email, SIGNUP, codes.get(email))).code())
                .isEqualTo("CODE_EXPIRED");
    }

    @Test
    void 다섯_번_틀리면_맞는_코드도_쓸_수_없다() {
        send(email);
        for (int i = 0; i < 5; i++) {
            assertThat(browser().post("/api/auth/email/verify", code(email, SIGNUP, wrongCode())).code())
                    .isEqualTo("CODE_MISMATCH");
        }
        assertThat(browser().post("/api/auth/email/verify", code(email, SIGNUP, codes.get(email))).code())
                .isEqualTo("CODE_DISCARDED");
    }

    @Test
    void 동시에_스무_번_틀려도_다섯_번만_비교한다() throws Exception {
        send(email);
        String wrong = wrongCode();
        List<String> results = together(20, () -> browser().post("/api/auth/email/verify", code(email, SIGNUP, wrong)).code());
        assertThat(results).filteredOn("CODE_MISMATCH"::equals).hasSize(5);
    }

    @Test
    void 일_분_안에는_다시_보낼_수_없다() {
        assertThat(send(email).status()).isEqualTo(204);
        assertThat(send(email).status()).isEqualTo(429);
        skipCooldown(email);
        assertThat(send(email).status()).isEqualTo(204);
    }

    @Test
    void 동시에_열_번_눌러도_한_번만_보낸다() throws Exception {
        List<Integer> results = together(10, () -> send(email).status());
        assertThat(results).filteredOn(s -> s == 204).hasSize(1);
        assertThat(results).filteredOn(s -> s == 429).hasSize(9);
        verify(mailSender, times(1)).sendCode(eq(email), any(), anyString());
    }

    @Test
    void 하루에_다섯_번까지만_보내고_다음_날_풀린다() {
        for (int i = 0; i < 5; i++) {
            assertThat(send(email).status()).isEqualTo(204);
            skipCooldown(email);
        }
        assertThat(send(email).status()).isEqualTo(429);
        jdbc.update("UPDATE email_send_limit SET sent_date = CURDATE() - INTERVAL 1 DAY WHERE email = ?", email);
        assertThat(send(email).status()).isEqualTo(204);
    }

    @Test
    void 서비스_전체_한도를_넘으면_보내지_않는다() {
        jdbc.update("INSERT INTO email_send_limit (email, sent_date, sent_count) VALUES ('*', CURDATE(), 300)");
        assertThat(send(email).code()).isEqualTo("MAIL_UNAVAILABLE");
        assertThat(count("SELECT COUNT(*) FROM email_send_limit WHERE email = ?", email)).isZero();
    }

    @Test
    void 가입된_메일인지_응답으로_알_수_없다() {
        signup(browser(), email);
        skipCooldown(email);

        Browser.Result joined = send(email);
        Browser.Result unknown = send(newEmail());
        assertThat(joined.status()).isEqualTo(unknown.status()).isEqualTo(204);
        assertThat(joined.body()).isEqualTo(unknown.body());
        verify(mailSender).sendAlreadyJoined(email);

        // 가입하지 않은 메일의 비밀번호 찾기도 같은 응답이고, 메일은 가지 않음
        String nobody = newEmail();
        assertThat(browser().post("/api/auth/email/send", mail(nobody, PASSWORD_RESET)).status()).isEqualTo(204);
        waitDelivered();
        verify(mailSender, never()).sendCode(eq(nobody), any(), anyString());
        assertThat(browser().post("/api/auth/email/verify", code(nobody, PASSWORD_RESET, "123456")).code())
                .isEqualTo("CODE_MISMATCH");
    }

    @Test
    void 비슷한_글자로_남의_메일인_척할_수_없다() {
        assertThat(send("ríme@test.com").status()).isEqualTo(400);
    }

    @Test
    void 메일_설정이_없으면_안내한다() {
        when(mailSender.available()).thenReturn(false);
        assertThat(send(email).code()).isEqualTo("MAIL_UNAVAILABLE");
    }

    @Test
    void 가입_인증_로그인마다_세션_ID가_바뀐다() {
        Browser browser = browser();
        verifyEmail(browser, email, SIGNUP);
        String verified = browser.sessionCookie();
        browser.post("/api/members/signup", signupForm());
        String joined = browser.sessionCookie();
        browser.post("/api/members/login", loginForm(email, PASSWORD));
        String loggedIn = browser.sessionCookie();

        assertThat(List.of(verified, joined, loggedIn)).doesNotContainNull().doesNotHaveDuplicates();
    }

    static <T> List<T> together(int n, Callable<T> task) throws Exception {
        try (ExecutorService pool = Executors.newFixedThreadPool(n)) {
            List<Future<T>> futures = pool.invokeAll(IntStream.range(0, n).mapToObj(i -> task).toList());
            List<T> results = new java.util.ArrayList<>();
            for (Future<T> future : futures) results.add(future.get());
            return results;
        }
    }
}
