package com.yeoksamunni.support;

import com.yeoksamunni.auth.dto.EmailPurpose;
import com.yeoksamunni.auth.service.AuthMailSender;
import com.yeoksamunni.face.service.AiEngineClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

// 진짜 서버와 MySQL로 하는 API 테스트. 개발용 DB와 섞이지 않게 yeoksam_test를 씀 (없으면 자동 생성)
// 메일과 AI 서버는 가짜
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:mysql://localhost:3306/${TEST_DB:yeoksam_test}?serverTimezone=Asia/Seoul&characterEncoding=UTF-8&createDatabaseIfNotExist=true",
        "spring.mail.username=", "spring.mail.password=", "yeoksam.mail.backup-username=", "yeoksam.mail.backup-password=", "yeoksam.toss.client-key=", "yeoksam.toss.secret-key=", "yeoksam.guest.per-ip-per-hour=1000"})
public abstract class ApiTest {

    protected static final String PASSWORD = "password1234";

    @LocalServerPort
    protected int port;
    @Autowired
    protected JdbcTemplate jdbc;
    @MockitoBean
    protected AuthMailSender mailSender;
    @MockitoBean
    protected AiEngineClient aiEngineClient;

    protected final Map<String, String> codes = new ConcurrentHashMap<>(); // 메일로 보낸 인증번호

    @BeforeEach
    void catchMail() {
        jdbc.update("DELETE FROM email_verification"); // 지난 실행이 중간에 끊겨 PENDING이 남은 경우
        clean();
        when(mailSender.available()).thenReturn(true);
        doAnswer(call -> codes.put(call.getArgument(0), call.getArgument(2)))
                .when(mailSender).sendCode(anyString(), any(), anyString());
    }

    @AfterEach
    void clean() {
        waitDelivered();
        jdbc.update("DELETE FROM member"); // 리포트, 일정, 글도 같이 지워짐
        jdbc.update("DELETE FROM SPRING_SESSION");
        jdbc.update("DELETE FROM email_verification");
        jdbc.update("DELETE FROM email_send_limit");
    }

    // 메일은 다른 스레드에서 보내므로 끝날 때까지 기다림
    protected void waitDelivered() {
        long until = System.currentTimeMillis() + 5000;
        while (count("SELECT COUNT(*) FROM email_verification WHERE send_status = 'PENDING'") > 0) {
            assertThat(System.currentTimeMillis()).as("메일 발송이 끝나지 않음").isLessThan(until);
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    protected Browser browser() {
        return new Browser(port);
    }

    protected static String newEmail() {
        return UUID.randomUUID() + "@test.com";
    }

    protected static Map<String, Object> mail(String email, EmailPurpose purpose) {
        return Map.of("email", email, "purpose", purpose);
    }

    protected static Map<String, Object> code(String email, EmailPurpose purpose, String code) {
        return Map.of("email", email, "purpose", purpose, "code", code);
    }

    protected static Map<String, Object> signupForm() {
        return Map.of("password", PASSWORD, "nickname", "기림", "gender", "F", "phone", "010-1234-5678", "privacyAgreed", true);
    }

    protected static Map<String, Object> loginForm(String email, String password) {
        return Map.of("email", email, "password", password);
    }

    protected void verifyEmail(Browser browser, String email, EmailPurpose purpose) {
        assertThat(browser.post("/api/auth/email/send", mail(email, purpose)).status()).isEqualTo(204);
        waitDelivered();
        assertThat(browser.post("/api/auth/email/verify", code(email, purpose, codes.get(email))).status()).isEqualTo(204);
    }

    protected Browser.Result signup(Browser browser, String email) {
        verifyEmail(browser, email, EmailPurpose.SIGNUP);
        return browser.post("/api/members/signup", signupForm());
    }

    // 1분 재전송 제한이 지난 것으로
    protected void skipCooldown(String email) {
        jdbc.update("UPDATE email_send_limit SET last_sent_at = NOW() - INTERVAL 61 SECOND WHERE email = ?", email);
    }

    protected int count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Integer.class, args);
    }
}
