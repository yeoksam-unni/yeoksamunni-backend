package com.yeoksamunni.report;

import com.yeoksamunni.support.ApiTest;
import com.yeoksamunni.support.Browser;
import com.yeoksamunni.support.FakeSmtp;
import com.yeoksamunni.support.FakeSmtp.Mode;
import com.yeoksamunni.support.Together;
import com.yeoksamunni.face.dto.AiMood;
import com.yeoksamunni.face.dto.AiReport;
import jakarta.mail.BodyPart;
import jakarta.mail.Multipart;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

// 이메일로 리포트 받기: 발송, 예비 계정, 한 번만 보내기, 24시간 링크. 메일 서버는 FakeSmtp
@ExtendWith(OutputCaptureExtension.class)
@TestPropertySource(properties = {
        "spring.mail.host=localhost", "spring.mail.username=main@test.com", "spring.mail.password=pw",
        "yeoksam.mail.backup-username=spare@test.com", "yeoksam.mail.backup-password=pw",
        "spring.mail.properties.mail.smtp.starttls.enable=false", "spring.mail.properties.mail.smtp.starttls.required=false",
        "yeoksam.app-url=https://app.test", "logging.level.com.yeoksamunni=DEBUG", "logging.level.org.springframework.web=DEBUG"})
class ReportSendApiTest extends ApiTest {

    private static final FakeSmtp smtp = new FakeSmtp();
    private static final String MAIN = "main@test.com";
    private static final String SPARE = "spare@test.com";
    private static final Pattern LINK = Pattern.compile("https://app\\.test/#/r/([\\w-]{43})");

    @DynamicPropertySource
    static void smtpPort(DynamicPropertyRegistry registry) {
        registry.add("spring.mail.port", smtp::port);
    }

    private final String email = newEmail();
    private Browser member;
    private long reportId;

    @BeforeEach
    void report() {
        smtp.reset();
        when(aiEngineClient.pursuitMood(any(), any())).thenReturn(new AiMood("맑은 느낌", List.of("청순"), "llm"));
        when(aiEngineClient.report(any(), any(), any(), any(), any())).thenReturn(new AiReport(List.of(), Map.of(), "비밀 요약"));
        member = browser();
        assertThat(signup(member, email).status()).isEqualTo(201);
        reportId = newReport(member, "비밀 제목");
    }

    private long newReport(Browser who, String title) {
        Browser.Result created = who.post("/api/reports", Map.of("title", title, "memo", "비밀 메모",
                "edits", List.of(Map.of("filterCode", "F1_jaw_lift", "strength", 5))));
        assertThat(created.status()).isEqualTo(201);
        return created.body().path("id").asLong();
    }

    private static Browser.Result send(Browser who, long id, String key, Map<String, ?> body) {
        return who.post("/api/reports/" + id + "/email", body, "Idempotency-Key", key);
    }

    private Browser.Result send(String key) {
        return send(member, reportId, key, Map.of());
    }

    private static String newKey() {
        return UUID.randomUUID().toString();
    }

    private String column(String name) {
        return jdbc.queryForObject("SELECT " + name + " FROM report_send ORDER BY id DESC LIMIT 1", String.class);
    }

    private static Browser.Result open(Browser who, String token) {
        return who.send("GET", "/api/shared-reports", null, "X-Report-Token", token);
    }

    private Browser.Result open(String token) {
        return open(browser(), token);
    }

    private static void assertExpired(Browser.Result result) {
        assertThat(result.status()).isEqualTo(404);
        assertThat(result.code()).isEqualTo("LINK_EXPIRED");
        assertThat(result.body().path("message").asString()).isEqualTo("링크가 만료됐어요. 앱에서 다시 받아 주세요");
    }

    // 마지막으로 온 메일을 글자로 품
    private static String lastMail() {
        try {
            MimeMessage message = new MimeMessage(null, new ByteArrayInputStream(
                    smtp.mails.getLast().raw().getBytes(StandardCharsets.UTF_8)));
            return message.getSubject() + "\n" + text(message.getContent());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String text(Object content) throws Exception {
        if (!(content instanceof Multipart parts)) {
            return content.toString();
        }
        StringBuilder all = new StringBuilder();
        for (int i = 0; i < parts.getCount(); i++) {
            BodyPart part = parts.getBodyPart(i);
            assertThat(part.getFileName()).as("첨부 없음").isNull();
            all.append(text(part.getContent())).append('\n');
        }
        return all.toString();
    }

    private static String lastToken() {
        Matcher link = LINK.matcher(lastMail());
        assertThat(link.find()).isTrue();
        return link.group(1);
    }

    @Test
    void 가입한_이메일로_링크만_보내고_개인_정보는_넣지_않는다() {
        Browser.Result sent = send(member, reportId, newKey(), Map.of("email", "other@test.com")); // 회원이 보낸 주소는 무시
        assertThat(sent.status()).isEqualTo(200);
        assertThat(sent.body().path("to").asString()).isEqualTo(email.charAt(0) + "***@test.com");

        assertThat(smtp.mails).hasSize(1);
        assertThat(smtp.mails.getFirst().to()).isEqualTo(email);
        assertThat(lastMail()).startsWith("[역삼언니] 상담 리포트가 준비됐어요").contains("24시간", "리포트 보기")
                .doesNotContain("기림", "비밀", "F1_jaw", "data:image");
        assertThat(column("status")).isEqualTo("SENT");
        assertThat(column("account")).isEqualTo("PRIMARY");
    }

    @Test
    void 기본_계정이_실패하면_예비_계정으로_보내고_기록한다() {
        smtp.mode(MAIN, Mode.LIMIT);
        assertThat(send(newKey()).status()).isEqualTo(200);
        assertThat(smtp.mails).extracting(FakeSmtp.Mail::account).containsExactly(SPARE);
        assertThat(column("account")).isEqualTo("BACKUP");
    }

    @Test
    void 둘_다_실패하면_안내하고_새_요청으로_바로_다시_보낼_수_있다() {
        smtp.mode(MAIN, Mode.AUTH_FAIL);
        smtp.mode(SPARE, Mode.DROP);
        String key = newKey();
        for (int i = 0; i < 2; i++) { // 같은 키는 다시 보내지 않고 같은 답
            Browser.Result failed = send(key);
            assertThat(failed.status()).isEqualTo(503);
            assertThat(failed.body().path("message").asString())
                    .isEqualTo("지금은 메일을 보낼 수 없어요. 내 리포트에서 바로 확인해 주세요");
        }
        assertThat(smtp.logins).containsExactly(MAIN, SPARE);
        assertThat(column("status")).isEqualTo("FAILED");
        assertThat(column("account")).isNull();

        smtp.reset();
        assertThat(send(newKey()).status()).isEqualTo(200);
        assertThat(count("SELECT COUNT(*) FROM report_send")).isEqualTo(2);
    }

    @Test
    void 같은_요청_키로_20건이_동시에_와도_한_번만_보낸다() throws Exception {
        smtp.delay(500);
        String key = newKey();
        List<Browser.Result> results = Together.run(20, () -> send(key));
        assertThat(results).extracting(Browser.Result::status).containsOnly(200, 409);
        assertThat(smtp.mails).hasSize(1);
        assertThat(send(key).status()).isEqualTo(200);
        assertThat(smtp.mails).hasSize(1);
        assertThat(count("SELECT COUNT(*) FROM report_send")).isEqualTo(1);
    }

    @Test
    void 요청_키가_달라도_같은_리포트_20건은_한_번만_보낸다() throws Exception {
        smtp.delay(500);
        List<Browser.Result> results = Together.run(20, () -> send(newKey()));
        assertThat(results).filteredOn(r -> r.status() == 200).hasSize(1);
        assertThat(results).filteredOn(r -> r.status() == 429).hasSize(19);
        assertThat(smtp.mails).hasSize(1);
    }

    @Test
    void 같은_리포트는_1분_뒤에_다시_보내고_다른_리포트는_바로_보낸다() {
        assertThat(send(newKey()).status()).isEqualTo(200);
        assertThat(send(newKey()).code()).isEqualTo("REPORT_SEND_LIMIT");
        assertThat(send(member, newReport(member, "둘째"), newKey(), Map.of()).status()).isEqualTo(200);

        jdbc.update("UPDATE report_send SET finished_at = finished_at - INTERVAL 61 SECOND");
        assertThat(send(newKey()).status()).isEqualTo(200);
        assertThat(smtp.mails).hasSize(3);
    }

    @Test
    void 회원은_하루_10번_받는_주소는_하루_5번까지다() {
        for (int i = 0; i < 5; i++) {
            assertThat(send(newKey()).status()).isEqualTo(200);
            jdbc.update("UPDATE report_send SET finished_at = finished_at - INTERVAL 61 SECOND");
        }
        assertThat(send(newKey()).code()).isEqualTo("EMAIL_LIMIT");

        jdbc.update("DELETE FROM email_send_limit");
        for (int i = 0; i < 5; i++) {
            assertThat(send(newKey()).status()).isEqualTo(200);
            jdbc.update("UPDATE report_send SET finished_at = finished_at - INTERVAL 61 SECOND");
        }
        jdbc.update("DELETE FROM email_send_limit");
        assertThat(send(newKey()).code()).isEqualTo("REPORT_SEND_LIMIT");
        assertThat(smtp.mails).hasSize(10);
    }

    @Test
    void 게스트는_입력한_주소로_받는다() {
        Browser guest = browser();
        assertThat(guest.post("/api/members/guest", Map.of()).status()).isBetween(200, 201);
        long id = newReport(guest, "게스트");
        assertThat(send(guest, id, newKey(), Map.of()).status()).isEqualTo(400);
        assertThat(send(guest, id, newKey(), Map.of("email", "주소 아님")).status()).isEqualTo(400);
        assertThat(send(guest, id, newKey(), Map.of("email", "a@test.com,b@test.com")).status()).isEqualTo(400);
        assertThat(smtp.mails).isEmpty();
        assertThat(send(guest, id, newKey(), Map.of("email", "guest@test.com")).status()).isEqualTo(200);
        assertThat(smtp.mails.getFirst().to()).isEqualTo("guest@test.com");
    }

    @Test
    void 남의_리포트나_요청_키_없는_요청은_보내지_않는다() {
        Browser other = browser();
        signup(other, newEmail());
        assertThat(send(other, reportId, newKey(), Map.of()).status()).isEqualTo(404);
        assertThat(browser().post("/api/reports/" + reportId + "/email", Map.of()).status()).isEqualTo(401);
        assertThat(member.post("/api/reports/" + reportId + "/email", Map.of()).status()).isEqualTo(400);
        assertThat(smtp.mails).isEmpty();
    }

    @Test
    void 링크로_로그인_없이_그_리포트만_열린다() {
        long second = newReport(member, "둘째");
        send(newKey());
        String token = lastToken();
        Browser stranger = browser();
        Browser.Result opened = open(stranger, token);
        assertThat(opened.status()).isEqualTo(200);
        assertThat(opened.body().path("id").asLong()).isEqualTo(reportId);
        assertThat(opened.body().toString()).doesNotContain("비밀 메모", email, "기림");

        // 링크를 열었다고 로그인되지 않음. 다른 리포트를 넣어도 같은 리포트만 나옴
        for (long id : new long[]{reportId, second}) {
            assertThat(stranger.send("GET", "/api/reports/" + id, null, "X-Report-Token", token).status()).isEqualTo(401);
        }
        assertThat(stranger.send("GET", "/api/shared-reports?id=" + second + "&reportId=" + second, null, "X-Report-Token", token)
                .body().path("id").asLong()).isEqualTo(reportId);
    }

    @Test
    void 만료되거나_위조한_토큰은_열리지_않는다() {
        send(newKey());
        String token = lastToken();
        assertExpired(open((token.charAt(0) == 'A' ? 'B' : 'A') + token.substring(1)));
        assertExpired(open(column("token_hash")));      // DB가 새어 나가도 해시로는 못 엶
        assertExpired(browser().get("/api/shared-reports"));

        jdbc.update("UPDATE report_send SET expires_at = NOW() + INTERVAL 5 SECOND");
        assertThat(open(token).status()).isEqualTo(200);
        jdbc.update("UPDATE report_send SET expires_at = NOW()");
        assertExpired(open(token));
    }

    @Test
    void 링크는_24시간이고_리포트를_지우면_바로_닫힌다() {
        send(newKey());
        String token = lastToken();
        assertThat(count("SELECT TIMESTAMPDIFF(MINUTE, created_at, expires_at) FROM report_send")).isEqualTo(24 * 60);
        assertThat(member.send("DELETE", "/api/reports/" + reportId, null).status()).isEqualTo(204);
        assertExpired(open(token));
    }

    // DEBUG로 켜도 남지 않아야 함
    @Test
    void 로그와_발송_기록에_주소_전체와_토큰이_남지_않는다(CapturedOutput log) {
        String before = log.getAll();
        smtp.mode(MAIN, Mode.LIMIT);
        send(newKey());
        String token = lastToken();
        open(token);
        jdbc.update("UPDATE report_send SET finished_at = finished_at - INTERVAL 61 SECOND");
        smtp.mode(SPARE, Mode.BAD_ADDRESS);
        assertThat(send(newKey()).status()).isEqualTo(503);

        String after = log.getAll().substring(before.length());
        assertThat(after).contains("예비 계정으로 다시 보냄", "리포트 발송 실패").doesNotContain(token, email);
        String rows = jdbc.queryForList("SELECT * FROM report_send").toString()
                + jdbc.queryForList("SELECT * FROM email_send_limit WHERE email LIKE 'report:%'");
        assertThat(rows).doesNotContain(email, token);
    }
}
