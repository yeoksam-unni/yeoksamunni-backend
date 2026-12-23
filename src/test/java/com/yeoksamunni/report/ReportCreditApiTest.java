package com.yeoksamunni.report;

import com.yeoksamunni.common.exception.AiEngineException;
import com.yeoksamunni.face.dto.AiMood;
import com.yeoksamunni.face.dto.AiReport;
import com.yeoksamunni.support.ApiTest;
import com.yeoksamunni.support.Browser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// 리포트 생성(10)과 다른 문장 보기(2)의 차감·환불. 동시에 오는 경우는 ReportConcurrencyApiTest
class ReportCreditApiTest extends ApiTest {

    private static final AiReport REPORT = new AiReport(List.of(), Map.of(), "요약");
    private static final AiEngineException AI_DOWN = new AiEngineException(HttpStatus.SERVICE_UNAVAILABLE, "꺼짐");

    private Browser member;

    @BeforeEach
    void start() {
        member = browser();
        assertThat(signup(member, newEmail()).status()).isEqualTo(201);
        mood("llm");
        when(aiEngineClient.report(any(), any(), any(), any(), any())).thenReturn(REPORT);
    }

    private void mood(String source) {
        doReturn(new AiMood("맑은 느낌", List.of("청순"), source)).when(aiEngineClient).pursuitMood(any(), any());
    }

    private Browser.Result create(String... headers) {
        return member.post("/api/reports", Map.of("title", "제목",
                "edits", List.of(Map.of("filterCode", "F1_jaw_lift", "strength", 5))), headers);
    }

    private Browser.Result otherLine(long reportId) {
        return member.send("PUT", "/api/reports/" + reportId + "/pursuit", Map.of("types", List.of("청순")));
    }

    private int balance() {
        return member.get("/api/credits").body().path("balance").asInt();
    }

    private int lines(String type) {
        return count("SELECT COUNT(*) FROM credit_ledger WHERE type = ?", type);
    }

    private int retry() {
        return count("SELECT pursuit_retry FROM report");
    }

    @Test
    void 만들면_10_다른_문장은_2를_차감한다() {
        long id = create().body().path("id").asLong();
        assertThat(balance()).isEqualTo(40);
        assertThat(otherLine(id).status()).isEqualTo(200);
        assertThat(balance()).isEqualTo(38);
    }

    @Test
    void 끝난_요청이나_처리_중인_요청을_다시_보내면_차감하지_않는다() {
        create("Idempotency-Key", "key-1");
        assertThat(create("Idempotency-Key", "key-1").status()).isEqualTo(201);
        assertThat(balance()).isEqualTo(40);

        jdbc.update("UPDATE report_request SET status = 'PROCESSING', report_id = NULL");
        assertThat(create("Idempotency-Key", "key-1").status()).isEqualTo(409);
        assertThat(balance()).isEqualTo(40);
        assertThat(lines("USE")).isEqualTo(1);
        assertThat(lines("REFUND")).isZero();
    }

    @Test
    void 리포트를_만들다_AI가_실패하면_환불하고_같은_키로_다시_할_수_있다() {
        doThrow(AI_DOWN).doReturn(REPORT).when(aiEngineClient).report(any(), any(), any(), any(), any());

        assertThat(create("Idempotency-Key", "key-1").status()).isEqualTo(503);
        assertThat(balance()).isEqualTo(50);
        assertThat(lines("REFUND")).isEqualTo(1);

        assertThat(create("Idempotency-Key", "key-1").status()).isEqualTo(201);
        assertThat(balance()).isEqualTo(40);
    }

    @Test
    void 요청_키가_없어도_AI가_실패하면_환불한다() {
        doThrow(AI_DOWN).when(aiEngineClient).report(any(), any(), any(), any(), any());
        assertThat(create().status()).isEqualTo(503);
        assertThat(balance()).isEqualTo(50);
    }

    @Test
    void 다른_문장을_못_받으면_횟수와_크레딧을_같이_돌려준다() {
        long id = create().body().path("id").asLong();
        doThrow(AI_DOWN).when(aiEngineClient).pursuitMood(any(), any());

        assertThat(otherLine(id).status()).isEqualTo(503);
        assertThat(retry()).isZero();
        assertThat(balance()).isEqualTo(40);
        assertThat(lines("REFUND")).isEqualTo(1);
    }

    @Test
    void 준비된_문장으로_답하면_크레딧을_돌려준다() {
        long id = create().body().path("id").asLong();
        mood("fallback");
        assertThat(otherLine(id).status()).isEqualTo(200);
        assertThat(balance()).isEqualTo(40);
    }

    @Test
    void 직접_쓴_문장은_차감하지_않는다() {
        long id = create().body().path("id").asLong();
        assertThat(member.send("PUT", "/api/reports/" + id + "/pursuit", Map.of("line", "내 문장")).status()).isEqualTo(200);
        assertThat(balance()).isEqualTo(40);
    }

    @Test
    void 잔액이_부족하면_402이고_충전한_뒤_같은_키로_만들_수_있다() {
        jdbc.update("UPDATE credit_ledger SET amount = 9");
        assertThat(create("Idempotency-Key", "key-1").code()).isEqualTo("CREDIT_SHORT");
        verifyNoInteractions(aiEngineClient);

        jdbc.update("UPDATE credit_ledger SET amount = 10");
        assertThat(create("Idempotency-Key", "key-1").status()).isEqualTo(201);
        assertThat(balance()).isZero();
    }

    @Test
    void 잔액이_부족하면_다른_문장_보기_횟수를_쓰지_않는다() {
        long id = create().body().path("id").asLong();
        jdbc.update("UPDATE credit_ledger SET amount = 11 WHERE type = 'GRANT'");   // 남은 크레딧 1
        assertThat(otherLine(id).status()).isEqualTo(402);
        assertThat(retry()).isZero();
        assertThat(balance()).isEqualTo(1);
    }
}
