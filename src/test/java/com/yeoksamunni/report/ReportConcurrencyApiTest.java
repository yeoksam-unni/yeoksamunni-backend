package com.yeoksamunni.report;

import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.yeoksamunni.support.Browser;
import com.yeoksamunni.support.Photos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

// 문제 재현 테스트 (PROMPTS 6번). ReportServiceImpl을 고치기 전에는 셋 다 실패하는 것이 맞음
// AiEngineClient까지 진짜로 쓰고 AI 서버만 WireMock으로 대신함. 그래서 AiEngineClient가 가짜인 ApiTest를 상속하지 않음
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:mysql://localhost:3306/${TEST_DB:yeoksam_test}?serverTimezone=Asia/Seoul&characterEncoding=UTF-8&createDatabaseIfNotExist=true",
        "spring.mail.username=", "spring.mail.password=", "yeoksam.toss.client-key=", "yeoksam.toss.secret-key="})
class ReportConcurrencyApiTest {

    private static final int REQUESTS = 20;
    private static final int AI_DELAY_MS = 1000;
    private static final String PASSWORD = "password1234";
    private static final String MOOD = """
            {"line": "맑은 느낌", "types": ["청순"], "source": "llm"}""";
    private static final String REPORT = """
            {"recommendations": [], "reasons": {}, "summary": "요약"}""";

    @RegisterExtension
    static final WireMockExtension ai = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort().containerThreads(100)) // 동시 요청이 가짜 서버에서 줄 서지 않게
            .build();

    @DynamicPropertySource
    static void engineUrl(DynamicPropertyRegistry registry) {
        registry.add("yeoksam.engine.url", ai::baseUrl);
    }

    @LocalServerPort
    int port;
    @Autowired
    JdbcTemplate jdbc;

    private Browser member;
    private long memberId;

    @BeforeEach
    void login() {
        ai.stubFor(post("/mood/pursuit").willReturn(slowJson(MOOD)));
        ai.stubFor(post("/mood/now").willReturn(slowJson(MOOD)));
        ai.stubFor(post("/report").willReturn(slowJson(REPORT)));

        String email = UUID.randomUUID() + "@test.com";
        jdbc.update("INSERT INTO member (email, password, nickname, gender) VALUES (?, ?, '기림', 'F')",
                email, new BCryptPasswordEncoder().encode(PASSWORD));
        memberId = jdbc.queryForObject("SELECT id FROM member WHERE email = ?", Long.class, email);

        jdbc.update("INSERT INTO credit_ledger (member_id, type, amount, reason, ref_id) VALUES (?, 'GRANT', 50, 'signup', ?)",
                memberId, "signup:" + memberId);

        member = new Browser(port);
        assertThat(member.post("/api/members/login", Map.of("email", email, "password", PASSWORD)).status()).isEqualTo(200);
    }

    @AfterEach
    void clean() {
        jdbc.update("DELETE FROM member WHERE id = ?", memberId); // 리포트와 편집 기록도 같이 지워짐
        jdbc.update("DELETE FROM SPRING_SESSION");
    }

    @Test
    void 같은_요청_키로_동시에_스무_번_만들어도_리포트는_하나다() throws Exception {
        String key = UUID.randomUUID().toString();

        List<Integer> statuses = sendTogether(() ->
                member.post("/api/reports", createRequest(), "Idempotency-Key", key).status());

        assertSoftly(softly -> {
            softly.assertThat(reportCount()).as("저장된 리포트 수 (응답 %s)", statuses).isEqualTo(1);
            softly.assertThat(aiCalls("/report")).as("AI /report 호출 수").isEqualTo(1);
            softly.assertThat(uses()).as("차감 횟수").isEqualTo(1);
            softly.assertThat(balance()).as("잔액").isEqualTo(40);
        });
    }

    @Test
    void 잔액이_모자란데_스무_번_동시에_만들어도_음수가_되지_않는다() throws Exception {
        jdbc.update("UPDATE credit_ledger SET amount = 15 WHERE member_id = ?", memberId);   // 한 번(10)만 가능

        List<Integer> statuses = sendTogether(() -> member.post("/api/reports", createRequest(),
                "Idempotency-Key", UUID.randomUUID().toString()).status());

        assertSoftly(softly -> {
            softly.assertThat(statuses).as("통과").filteredOn(s -> s == 201).hasSize(1);
            softly.assertThat(statuses).as("크레딧 부족").filteredOn(s -> s == 402).hasSize(19);
            softly.assertThat(reportCount()).as("저장된 리포트 수").isEqualTo(1);
            softly.assertThat(aiCalls("/report")).as("AI /report 호출 수").isEqualTo(1);
            softly.assertThat(uses()).as("차감 횟수").isEqualTo(1);
            softly.assertThat(balance()).as("잔액").isEqualTo(5);
        });
    }

    @Test
    void 다른_문장_보기를_동시에_스무_번_눌러도_세_번만_통과한다() throws Exception {
        long reportId = savedReport("청순");

        List<Integer> statuses = sendTogether(() ->
                member.send("PUT", "/api/reports/" + reportId + "/pursuit", Map.of("types", List.of("청순"))).status());

        assertSoftly(softly -> {
            softly.assertThat(statuses).as("통과").filteredOn(s -> s == 200).hasSize(3);
            softly.assertThat(statuses).as("거절").filteredOn(s -> s >= 400 && s < 500).hasSize(17);
            softly.assertThat(jdbc.queryForObject("SELECT pursuit_retry FROM report WHERE id = ?", Integer.class, reportId))
                    .as("pursuit_retry").isEqualTo(3);
            softly.assertThat(uses()).as("차감 횟수").isEqualTo(3);
            softly.assertThat(balance()).as("잔액").isEqualTo(44);
        });
    }

    @Test
    void 지금_분위기만_실패하면_비워_두고_리포트는_저장한다() {
        ai.stubFor(post("/mood/now").willReturn(serverError().withFixedDelay(AI_DELAY_MS)));

        int status = member.post("/api/reports", Map.of("edits", edits(), "title", "재현",
                "image", Photos.base64("jpg", 10, 10), "moodConsent", true)).status();

        assertThat(aiCalls("/mood/now")).as("AI /mood/now를 실제로 불렀는지").isPositive();
        assertSoftly(softly -> {
            softly.assertThat(status).as("응답").isEqualTo(201);
            softly.assertThat(jdbc.queryForList("SELECT now_mood FROM report WHERE member_id = ?", String.class, memberId))
                    .as("저장된 리포트의 now_mood").hasSize(1).containsOnlyNulls();
        });
    }

    // 스레드 20개가 모두 준비되면 한꺼번에 보냄
    private static List<Integer> sendTogether(Callable<Integer> request) throws Exception {
        CyclicBarrier ready = new CyclicBarrier(REQUESTS);
        try (ExecutorService pool = Executors.newFixedThreadPool(REQUESTS)) {
            List<Future<Integer>> futures = pool.invokeAll(IntStream.range(0, REQUESTS)
                    .<Callable<Integer>>mapToObj(i -> () -> {
                        ready.await();
                        return request.call();
                    }).toList());
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> future : futures) statuses.add(future.get());
            return statuses;
        }
    }

    private static ResponseDefinitionBuilder slowJson(String body) {
        return okJson(body).withFixedDelay(AI_DELAY_MS);
    }

    private static List<Map<String, Object>> edits() {
        return List.of(Map.of("filterCode", "F1_jaw_lift", "strength", 5));
    }

    private static Map<String, Object> createRequest() {
        return Map.of("edits", edits(), "budget", "EFFECT", "title", "재현");
    }

    // 다른 문장 보기를 아직 한 번도 안 쓴 리포트
    private long savedReport(String pursuitTypes) {
        jdbc.update("INSERT INTO report (member_id, title, budget, pursuit_types, pursuit_line) VALUES (?, '재현', 'EFFECT', ?, '처음 문장')",
                memberId, pursuitTypes);
        long reportId = jdbc.queryForObject("SELECT id FROM report WHERE member_id = ?", Long.class, memberId);
        jdbc.update("INSERT INTO report_edit (report_id, filter_code, strength) VALUES (?, 'F1_jaw_lift', 5)", reportId);
        return reportId;
    }

    private int reportCount() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM report WHERE member_id = ?", Integer.class, memberId);
    }

    private int uses() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM credit_ledger WHERE member_id = ? AND type = 'USE'", Integer.class, memberId);
    }

    private int balance() {
        return jdbc.queryForObject("SELECT SUM(amount) FROM credit_ledger WHERE member_id = ?", Integer.class, memberId);
    }

    private static int aiCalls(String path) {
        return ai.findAll(postRequestedFor(urlEqualTo(path))).size();
    }
}
