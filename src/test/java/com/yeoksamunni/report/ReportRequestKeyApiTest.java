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
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// 요청 키(Idempotency-Key)의 상태별 처리. 동시에 처음 오는 경우는 ReportConcurrencyApiTest
class ReportRequestKeyApiTest extends ApiTest {

    private static final AiReport REPORT = new AiReport(List.of(), Map.of(), "요약");

    private Browser member;

    @BeforeEach
    void start() {
        member = browser();
        assertThat(signup(member, newEmail()).status()).isEqualTo(201);
        when(aiEngineClient.pursuitMood(any(), any())).thenReturn(new AiMood("맑은 느낌", List.of("청순"), "llm"));
        when(aiEngineClient.report(any(), any(), any(), any(), any())).thenReturn(REPORT);
    }

    private static Browser.Result create(Browser browser, String key, String title) {
        return browser.post("/api/reports", Map.of("title", title,
                "edits", List.of(Map.of("filterCode", "F1_jaw_lift", "strength", 5))), "Idempotency-Key", key);
    }

    private void aiReportCalled(int times) {
        verify(aiEngineClient, times(times)).report(any(), any(), any(), any(), any());
    }

    @Test
    void 끝난_요청을_다시_보내면_처음_리포트를_돌려준다() {
        Browser.Result first = create(member, "key-1", "제목");
        Browser.Result again = create(member, "key-1", "제목");

        assertThat(again.status()).isEqualTo(201);
        assertThat(again.body().path("id").asLong()).isEqualTo(first.body().path("id").asLong());
        aiReportCalled(1);
    }

    @Test
    void 같은_키에_다른_내용이면_422() {
        create(member, "key-1", "제목");
        Browser.Result other = create(member, "key-1", "다른 제목");

        assertThat(other.status()).isEqualTo(422);
        assertThat(other.code()).isEqualTo("REQUEST_KEY_REUSED");
        assertThat(count("SELECT COUNT(*) FROM report")).isEqualTo(1);
    }

    @Test
    void 처리_중이면_409() {
        create(member, "key-1", "제목");
        jdbc.update("UPDATE report_request SET status = 'PROCESSING', report_id = NULL");

        assertThat(create(member, "key-1", "제목").code()).isEqualTo("REQUEST_IN_PROGRESS");
        aiReportCalled(1);
    }

    @Test
    void 실패한_요청은_같은_키로_다시_만들_수_있다() {
        when(aiEngineClient.report(any(), any(), any(), any(), any()))
                .thenThrow(new AiEngineException(HttpStatus.SERVICE_UNAVAILABLE, "꺼짐")).thenReturn(REPORT);

        assertThat(create(member, "key-1", "제목").status()).isEqualTo(503);
        assertThat(create(member, "key-1", "제목").status()).isEqualTo(201);
        assertThat(count("SELECT COUNT(*) FROM report")).isEqualTo(1);
    }

    // 처리하다 서버가 죽어서 PROCESSING에 멈춘 상황
    @Test
    void 멈춘_요청을_동시에_스무_번_다시_보내도_한_번만_처리한다() throws Exception {
        create(member, "key-1", "제목");
        jdbc.update("DELETE FROM report");
        jdbc.update("UPDATE report_request SET status = 'PROCESSING', report_id = NULL, updated_at = NOW() - INTERVAL 6 MINUTE");
        jdbc.update("UPDATE credit_use SET status = 'PROCESSING', updated_at = NOW() - INTERVAL 6 MINUTE");
        when(aiEngineClient.report(any(), any(), any(), any(), any())).thenAnswer(call -> {
            Thread.sleep(500);
            return REPORT;
        });

        try (ExecutorService pool = Executors.newFixedThreadPool(20)) {
            pool.invokeAll(IntStream.range(0, 20)
                    .<Callable<Integer>>mapToObj(i -> () -> create(member, "key-1", "제목").status()).toList());
        }
        aiReportCalled(2); // 처음 1번 + 다시 처리 1번
        assertThat(count("SELECT SUM(amount) FROM credit_ledger")).isEqualTo(40); // 멈춘 차감은 환불하고 한 번만 다시 차감
        assertThat(count("SELECT COUNT(*) FROM report")).isEqualTo(1);
    }

    // 5분 넘게 걸린 요청과 그 키를 다시 잡은 요청이 둘 다 저장하려는 상황
    @Test
    void 만드는_사이_다른_요청이_먼저_끝냈으면_저장하지_않는다() {
        when(aiEngineClient.report(any(), any(), any(), any(), any())).thenAnswer(call -> {
            jdbc.update("UPDATE report_request SET status = 'COMPLETED'");
            return REPORT;
        });

        assertThat(create(member, "key-1", "제목").code()).isEqualTo("REQUEST_ALREADY_DONE");
        assertThat(count("SELECT COUNT(*) FROM report")).isZero();
    }

    @Test
    void 키는_회원마다_따로_본다() {
        Browser other = browser();
        signup(other, newEmail());

        assertThat(create(member, "key-1", "제목").status()).isEqualTo(201);
        assertThat(create(other, "key-1", "다른 제목").status()).isEqualTo(201);
        assertThat(count("SELECT COUNT(*) FROM report")).isEqualTo(2);
    }

    @Test
    void 키가_너무_길면_400() {
        assertThat(create(member, "k".repeat(65), "제목").status()).isEqualTo(400);
        aiReportCalled(0);
    }
}
