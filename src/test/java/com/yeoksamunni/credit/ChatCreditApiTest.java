package com.yeoksamunni.credit;

import com.yeoksamunni.common.exception.AiEngineException;
import com.yeoksamunni.face.dto.AiAnswer;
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

// 챗봇 질문 1번에 1크레딧, 잔액·내역 API
class ChatCreditApiTest extends ApiTest {

    private static final Map<String, String> QUESTION = Map.of("question", "많이 아파요?");

    private Browser browser;
    private long reportId;

    @BeforeEach
    void start() {
        browser = browser();
        assertThat(signup(browser, newEmail()).status()).isEqualTo(201);
        reportId = report(memberId(browser));
        when(aiEngineClient.ask(any(), any(), any(), any()))
                .thenReturn(new AiAnswer("ok", List.of(), "조금 따끔해요", List.of(), "많이 아파요?"));
    }

    private static long memberId(Browser browser) {
        return browser.get("/api/members/me").body().path("id").asLong();
    }

    private long report(long memberId) {
        jdbc.update("INSERT INTO report (member_id, title, budget) VALUES (?, '리포트', 'EFFECT')", memberId);
        return jdbc.queryForObject("SELECT MAX(id) FROM report", Long.class);
    }

    private static int balance(Browser browser) {
        return browser.get("/api/credits").body().path("balance").asInt();
    }

    private Browser.Result ask(String... headers) {
        return browser.post("/api/reports/" + reportId + "/chat", QUESTION, headers);
    }

    @Test
    void 질문하면_차감되고_내역에_남는다() {
        assertThat(balance(browser)).isEqualTo(50);
        assertThat(ask().status()).isEqualTo(200);
        assertThat(balance(browser)).isEqualTo(49);

        var ledger = browser.get("/api/credits/ledger").body();
        assertThat(ledger.size()).isEqualTo(2);
        assertThat(ledger.get(0).path("type").asString()).isEqualTo("USE");
        assertThat(ledger.get(0).path("reason").asString()).isEqualTo("chat");
        long last = ledger.get(0).path("id").asLong();
        assertThat(browser.get("/api/credits/ledger?before=" + last).body().size()).isEqualTo(1);
    }

    @Test
    void 같은_키로_다시_보내면_저장된_답을_주고_차감하지_않는다() {
        Browser.Result first = ask("Idempotency-Key", "chat-1");
        Browser.Result again = ask("Idempotency-Key", "chat-1");

        assertThat(again.status()).isEqualTo(200);
        assertThat(again.body().path("id").asLong()).isEqualTo(first.body().path("id").asLong());
        assertThat(balance(browser)).isEqualTo(49);
        verify(aiEngineClient, times(1)).ask(any(), any(), any(), any());
    }

    @Test
    void AI가_실패하면_환불된다() {
        when(aiEngineClient.ask(any(), any(), any(), any()))
                .thenThrow(new AiEngineException(HttpStatus.SERVICE_UNAVAILABLE, "꺼짐"));
        assertThat(ask("Idempotency-Key", "chat-1").status()).isEqualTo(503);
        assertThat(balance(browser)).isEqualTo(50);
        assertThat(count("SELECT COUNT(*) FROM credit_ledger WHERE type = 'REFUND'")).isEqualTo(1);
    }

    @Test
    void 잔액이_부족하면_402이고_AI를_부르지_않는다() {
        jdbc.update("UPDATE credit_ledger SET amount = 0");
        Browser.Result result = ask();
        assertThat(result.status()).isEqualTo(402);
        assertThat(result.code()).isEqualTo("CREDIT_SHORT");
        verify(aiEngineClient, never()).ask(any(), any(), any(), any());
        // 내 리포트가 아니면 잔액을 보기 전에 404
        assertThat(browser.post("/api/reports/999999999/chat", QUESTION).status()).isEqualTo(404);
    }

    @Test
    void 게스트는_적게_받고_가입하면_더_받는다() {
        Browser guest = browser();
        assertThat(guest.post("/api/members/guest", null).status()).isEqualTo(201);
        assertThat(balance(guest)).isEqualTo(30);
        assertThat(signup(guest, newEmail()).status()).isEqualTo(201);
        assertThat(balance(guest)).isEqualTo(80);
    }

    @Test
    void 로그인하지_않으면_볼_수_없다() {
        assertThat(browser().get("/api/credits").status()).isEqualTo(401);
    }
}
