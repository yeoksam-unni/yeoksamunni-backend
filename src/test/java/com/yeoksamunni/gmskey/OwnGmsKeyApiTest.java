package com.yeoksamunni.gmskey;

import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import com.yeoksamunni.common.exception.AiEngineException;
import com.yeoksamunni.support.Browser;
import com.yeoksamunni.support.Photos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

// 내 GMS 키: 차감 0, AI 서버로 전달, 그리고 키가 로그·예외·응답·DB 어디에도 남지 않는지
// AI 서버와 GMS는 WireMock. 로그는 평소보다 자세하게(DEBUG) 켜고 확인
@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:mysql://localhost:3306/${TEST_DB:yeoksam_test}?serverTimezone=Asia/Seoul&characterEncoding=UTF-8&createDatabaseIfNotExist=true",
        "spring.mail.username=", "spring.mail.password=", "yeoksam.toss.client-key=", "yeoksam.toss.secret-key=",
        "yeoksam.gms.own-key-enabled=true",
        "logging.level.com.yeoksamunni=TRACE", "logging.level.org.springframework=DEBUG"})
class OwnGmsKeyApiTest {

    private static final String KEY = "GMS1-fake-own-key-for-tests-Z9X8";
    private static final String PATH = "/api/members/me/gms-key";
    private static final String PASSWORD = "password1234";
    private static final String MOOD = """
            {"line": "맑은 느낌", "types": ["청순"], "source": "llm"}""";

    @RegisterExtension
    static final WireMockExtension ai = WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

    @DynamicPropertySource
    static void urls(DynamicPropertyRegistry registry) {
        registry.add("yeoksam.engine.url", ai::baseUrl);
        registry.add("yeoksam.gms.url", ai::baseUrl);
    }

    @LocalServerPort
    int port;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    GmsKeyChecker checker;

    private String email;
    private long memberId;
    private Browser member;
    private final List<String> responses = new ArrayList<>();

    @BeforeEach
    void login() {
        ai.stubFor(post("/v1/messages").willReturn(okJson("{}")));
        ai.stubFor(post("/mood/now").willReturn(okJson(MOOD)));
        ai.stubFor(post("/mood/pursuit").willReturn(okJson(MOOD)));
        ai.stubFor(post("/face-shape").willReturn(okJson("""
                {"frontal": false, "retake": "정면으로"}""")));
        ai.stubFor(post("/report").willReturn(okJson("""
                {"recommendations": [], "reasons": {}, "summary": "요약"}""")));
        ai.stubFor(post("/rag/ask").willReturn(okJson("""
                {"status": "ok", "procedure_ids": [], "answer": "따끔해요", "evidence": [], "masked_question": "아파요?"}""")));
        ai.stubFor(post("/report/questions").willReturn(okJson("""
                {"questions": []}""")));

        email = UUID.randomUUID() + "@test.com";
        jdbc.update("INSERT INTO member (email, password, nickname, gender) VALUES (?, ?, '기림', 'F')",
                email, new BCryptPasswordEncoder().encode(PASSWORD));
        memberId = jdbc.queryForObject("SELECT id FROM member WHERE email = ?", Long.class, email);
        member = loggedIn();
    }

    @AfterEach
    void clean() {
        jdbc.update("DELETE FROM member WHERE id = ?", memberId);
        jdbc.update("DELETE FROM SPRING_SESSION");
    }

    private Browser loggedIn() {
        Browser browser = new Browser(port);
        assertThat(login(browser).status()).isEqualTo(200);
        return browser;
    }

    private Browser.Result login(Browser browser) {
        return browser.post("/api/members/login", Map.of("email", email, "password", PASSWORD));
    }

    private Browser.Result keep(Browser.Result result) {
        responses.add(result.toString());
        return result;
    }

    private Browser.Result putKey(String key) {
        return keep(member.send("PUT", PATH, Map.of("key", key)));
    }

    private Browser.Result createReport() {
        return keep(member.post("/api/reports", Map.of("title", "leak-control", "image", Photos.base64("jpg", 10, 10), "moodConsent", true,
                "landmarks", List.of(List.of(0.1, 0.2, 0.3)),
                "edits", List.of(Map.of("filterCode", "F1_jaw_lift", "strength", 5)))));
    }

    private Browser.Result otherLine(long reportId) {
        return keep(member.send("PUT", "/api/reports/" + reportId + "/pursuit", Map.of("types", List.of("청순"))));
    }

    private String masked(Browser browser) {
        return browser.get(PATH).body().path("masked").asString(null);
    }

    private List<Map<String, Object>> ledger() {
        return jdbc.queryForList("SELECT type, amount, reason FROM credit_ledger WHERE member_id = ? ORDER BY id", memberId);
    }

    @Test
    void 키를_넣으면_잔액이_없어도_쓰고_원장에는_0으로_남는다() {
        assertThat(createReport().status()).isEqualTo(402);

        Browser.Result saved = putKey("  " + KEY + " ");
        assertThat(saved.status()).isEqualTo(200);
        assertThat(saved.body().path("masked").asString()).isEqualTo("GMS1••••Z9X8");
        assertThat(masked(member)).isEqualTo("GMS1••••Z9X8");

        long id = createReport().body().path("id").asLong();
        assertThat(otherLine(id).status()).isEqualTo(200);
        assertThat(member.post("/api/reports/" + id + "/chat", Map.of("question", "아파요?")).status()).isEqualTo(200);

        assertThat(ledger()).hasSize(3).allSatisfy(line -> assertThat(line)
                .containsEntry("type", "USE").containsEntry("amount", 0).containsEntry("reason", "own-key"));

        // 키를 지우면 다시 크레딧으로
        assertThat(member.send("DELETE", PATH, null).status()).isEqualTo(204);
        assertThat(masked(member)).isNull();
        assertThat(createReport().status()).isEqualTo(402);
    }

    @Test
    void Claude를_부르는_요청에만_키를_보낸다() {
        putKey(KEY);
        long id = createReport().body().path("id").asLong();       // 지금 분위기와 추구미는 다른 스레드에서 부름
        otherLine(id);
        member.post("/api/reports/" + id + "/questions", null);     // 대화가 없고 추천도 없으면 AI를 부르지 않음
        member.post("/api/reports/" + id + "/chat", Map.of("question", "아파요?"));
        member.post("/api/reports/" + id + "/questions", null);

        for (String path : List.of("/mood/now", "/mood/pursuit", "/report", "/rag/ask", "/report/questions")) {
            assertThat(sent(path)).as(path).isNotEmpty()
                    .allSatisfy(request -> assertThat(request.getHeader("X-GMS-Key")).isEqualTo(KEY));
        }
        assertThat(sent("/face-shape")).isNotEmpty()
                .allSatisfy(request -> assertThat(request.containsHeader("X-GMS-Key")).isFalse());
        assertThat(sent("/v1/messages")).hasSize(1)
                .allSatisfy(request -> assertThat(request.getHeader("x-api-key")).isEqualTo(KEY));
    }

    @Test
    void 다른_회원이나_키가_없는_요청에는_키가_섞이지_않는다() {
        putKey(KEY);
        createReport();
        ai.resetRequests();

        // 같은 회원의 다른 기기: 키를 넣지 않았으니 크레딧으로
        jdbc.update("INSERT INTO credit_ledger (member_id, type, amount, reason, ref_id) VALUES (?, 'GRANT', 50, 'signup', ?)",
                memberId, "signup:" + memberId);
        member = loggedIn();
        for (int i = 0; i < 3; i++) {       // 앞 요청이 쓴 스레드를 다시 쓰도록 여러 번
            assertThat(createReport().status()).isEqualTo(201);
        }
        assertThat(ai.findAll(anyRequestedFor(anyUrl()))).isNotEmpty()
                .allSatisfy(request -> assertThat(request.containsHeader("X-GMS-Key")).isFalse());
        assertThat(jdbc.queryForObject("SELECT SUM(amount) FROM credit_ledger WHERE member_id = ?", Integer.class, memberId))
                .isEqualTo(20);
    }

    @Test
    void 로그아웃하거나_다시_로그인하면_사라진다() {
        putKey(KEY);
        assertThat(member.post("/api/members/logout", null).status()).isEqualTo(204);
        login(member);
        assertThat(masked(member)).isNull();

        putKey(KEY);
        login(member);
        assertThat(masked(member)).isNull();
    }

    @Test
    void 확인되지_않은_키는_넣지_않는다() {
        ai.stubFor(post("/v1/messages").willReturn(aResponse().withStatus(401).withBody("bad key " + KEY)));
        assertThat(putKey(KEY).code()).isEqualTo("GMS_KEY_INVALID");
        ai.stubFor(post("/v1/messages").willReturn(aResponse().withStatus(500).withBody("oops " + KEY)));
        assertThat(putKey(KEY).code()).isEqualTo("GMS_UNAVAILABLE");
        assertThat(putKey("short").status()).isEqualTo(400);
        assertThat(keep(member.send("PUT", PATH, Map.of())).status()).isEqualTo(400);
        assertThat(masked(member)).isNull();
        assertThat(new Browser(port).get(PATH).status()).isEqualTo(401);
    }

    @Test
    void 키는_로그와_응답과_DB에_남지_않는다(CapturedOutput output) {
        // 정상 흐름
        assertThat(putKey(KEY).status()).isEqualTo(200);
        keep(member.get(PATH));
        long id = createReport().body().path("id").asLong();
        assertThat(otherLine(id).status()).isEqualTo(200);
        keep(member.post("/api/reports/" + id + "/chat", Map.of("question", "아파요?")));
        keep(member.get("/api/credits/ledger"));

        // AI 서버가 오류 문구에 키를 넣어 보내도 가림
        ai.stubFor(post("/mood/pursuit").willReturn(jsonResponse("{\"detail\": \"GMS 오류 " + KEY + "\"}", 422)));
        Browser.Result failed = otherLine(id);
        assertThat(failed.status()).isEqualTo(422);
        assertThat(failed.body().path("message").asString()).isEqualTo("GMS 오류 ***");
        ai.stubFor(post("/report").willReturn(aResponse().withStatus(500).withBody(KEY)));
        assertThat(createReport().status()).isEqualTo(422);

        // 키 확인 실패, 형식 오류
        ai.stubFor(post("/v1/messages").willReturn(aResponse().withStatus(401).withBody(KEY)));
        putKey(KEY);
        ai.stubFor(post("/v1/messages").willReturn(aResponse().withStatus(500).withBody(KEY)));
        putKey(KEY);
        putKey(KEY + "\n" + KEY);
        putKey(KEY.repeat(10));
        assertThat(keep(member.send("PUT", PATH, List.of(KEY))).status()).isEqualTo(400);
        assertThat(keep(member.send("PUT", PATH, Map.of("key", Map.of("a", KEY)))).status()).isEqualTo(400);

        assertThat(masked(member)).isEqualTo("GMS1••••Z9X8");       // 키가 아직 살아 있는 상태에서 확인
        assertThat(responses).hasSizeGreaterThan(10).noneMatch(body -> body.contains(KEY));
        assertThat(output.getAll()).contains("PUT \"" + PATH + "\"")         // 자세한 로그가 켜져 있는지
                .doesNotContain(KEY);
        assertThat(tablesContaining("leak-control")).contains("report");     // 검사가 실제로 값을 찾는지
        assertThat(tablesContaining(KEY)).isEmpty();
    }

    @Test
    void 예외에도_키가_없다() {
        ai.stubFor(post("/v1/messages").willReturn(aResponse().withStatus(401).withBody(KEY)));
        assertThat(trace(() -> checker.check(KEY))).contains("ApiException").doesNotContain(KEY);
        ai.stubFor(post("/v1/messages").willReturn(aResponse().withStatus(500).withBody(KEY)));
        assertThat(trace(() -> checker.check(KEY))).contains("ApiException").doesNotContain(KEY);
        assertThat(trace(() -> checker.check(KEY + "\r\nX: 1"))).contains("BadRequestException").doesNotContain(KEY);
        assertThat(trace(() -> new GmsKeyChecker("http://localhost:1", "m").check(KEY)))
                .contains("ApiException").doesNotContain(KEY);
        assertThat(new GmsKeyRequest(KEY).toString()).doesNotContain(KEY);
    }

    // carry로 넘긴 스레드에서 난 예외도 그대로 전달되고, 끝나면 키가 남지 않음
    @Test
    void 넘긴_키는_일이_끝나면_스레드에_남지_않는다() {
        Throwable error = catchThrowable(() -> CurrentGmsKey.carry(() -> {
            throw new AiEngineException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE, "꺼짐");
        }).get());
        assertThat(error).isInstanceOf(AiEngineException.class);
        assertThat(CurrentGmsKey.get()).isNull();
    }

    private static List<LoggedRequest> sent(String path) {
        return ai.findAll(postRequestedFor(urlEqualTo(path)));
    }

    private static String trace(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        StringWriter text = new StringWriter();
        catchThrowable(call).printStackTrace(new PrintWriter(text));
        return text.toString();
    }

    // DB의 모든 테이블, 모든 칸(세션의 BLOB 포함)에서 찾음
    private List<String> tablesContaining(String text) {
        List<String> tables = jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = DATABASE()", String.class);
        assertThat(tables).contains("SPRING_SESSION_ATTRIBUTES", "credit_ledger", "credit_use", "report_request");
        return tables.stream().filter(table -> jdbc.queryForList("SELECT * FROM `" + table + "`").stream()
                .flatMap(row -> row.values().stream())
                .anyMatch(value -> value != null && (value instanceof byte[] bytes
                        ? new String(bytes, StandardCharsets.ISO_8859_1) : value.toString()).contains(text))).toList();
    }
}
