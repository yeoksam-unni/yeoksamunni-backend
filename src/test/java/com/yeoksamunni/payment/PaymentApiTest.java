package com.yeoksamunni.payment;

import com.github.tomakehurst.wiremock.client.MappingBuilder;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.http.Fault;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.yeoksamunni.support.ApiTest;
import com.yeoksamunni.support.Browser;
import com.yeoksamunni.support.Together;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

// 주문 → 승인 → 충전. 토스만 WireMock으로 대신함
@TestPropertySource(properties = {"yeoksam.toss.client-key=test_gck_FAKE", "yeoksam.toss.secret-key=test_gsk_FAKE"})
class PaymentApiTest extends ApiTest {

    private static final String CONFIRM = "/v1/payments/confirm";

    @RegisterExtension
    static final WireMockExtension toss = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort().containerThreads(50)).build();

    @DynamicPropertySource
    static void tossUrl(DynamicPropertyRegistry registry) {
        registry.add("yeoksam.toss.url", toss::baseUrl);
    }

    @Autowired
    PaymentService paymentService;

    private Browser browser;
    private String orderId;

    @BeforeEach
    void order() {
        browser = browser();
        assertThat(signup(browser, newEmail()).status()).isEqualTo(201);
        orderId = newOrder();
    }

    private String newOrder() {
        Browser.Result order = browser.post("/api/payments/orders", Map.of("productCode", "credit-50", "amount", 1));
        assertThat(order.status()).isEqualTo(201);
        assertThat(order.body().path("amount").asInt()).isEqualTo(1000);        // 화면이 보낸 금액은 무시
        assertThat(order.body().path("clientKey").asString()).isEqualTo("test_gck_FAKE");
        assertThat(order.body().toString()).doesNotContain("test_gsk_");
        return order.body().path("orderId").asString();
    }

    private Browser.Result confirm(Browser from, int amount) {
        return from.post("/api/payments/confirm", Map.of("paymentKey", "pay-" + orderId, "orderId", orderId, "amount", amount));
    }

    private Browser.Result confirm() {
        return confirm(browser, 1000);
    }

    private ResponseDefinitionBuilder payment(String status) {
        return okJson("""
                {"paymentKey": "pay-%s", "orderId": "%s", "status": "%s", "totalAmount": 1000, "method": "카드"}"""
                .formatted(orderId, orderId, status));
    }

    private static ResponseDefinitionBuilder error(int status, String code) {
        return jsonResponse("{\"code\": \"" + code + "\", \"message\": \"한도초과 혹은 잔액부족으로 결제에 실패했습니다.\"}", status);
    }

    private MappingBuilder lookup() {
        return get("/v1/payments/orders/" + orderId);
    }

    private int balance() {
        return browser.get("/api/credits").body().path("balance").asInt();
    }

    private int charges() {
        return count("SELECT COUNT(*) FROM credit_ledger WHERE type = 'CHARGE'");
    }

    private static String status(Browser.Result result) {
        return result.body().path("status").asString();
    }

    @Test
    void 승인되면_충전된다() {
        toss.stubFor(post(CONFIRM).willReturn(payment("DONE")));

        Browser.Result result = confirm();

        assertThat(result.status()).isEqualTo(200);
        assertThat(status(result)).isEqualTo("DONE");
        assertThat(balance()).isEqualTo(100);
        toss.verify(postRequestedFor(urlEqualTo(CONFIRM))
                .withBasicAuth(new com.github.tomakehurst.wiremock.client.BasicCredentials("test_gsk_FAKE", ""))
                .withHeader("Content-Length", matching("\\d+"))
                .withHeader("Idempotency-Key", equalTo(orderId)));
    }

    @Test
    void 같은_주문을_두_번_승인해도_한_번만_충전된다() {
        toss.stubFor(post(CONFIRM).willReturn(payment("DONE")));
        assertThat(status(confirm())).isEqualTo("DONE");
        assertThat(status(confirm())).isEqualTo("DONE");
        assertThat(charges()).isEqualTo(1);
        toss.verify(1, postRequestedFor(urlEqualTo(CONFIRM)));
    }

    @Test
    void 동시에_스무_번_승인해도_한_번만_충전된다() throws Exception {
        toss.stubFor(post(CONFIRM).willReturn(payment("DONE").withFixedDelay(300)));
        toss.stubFor(lookup().willReturn(payment("DONE")));      // 승인 중에 온 요청이 조회로 먼저 끝내도 한 번만

        List<Integer> statuses = Together.run(20, () -> confirm().status());

        assertThat(statuses).containsOnly(200);
        assertThat(charges()).isEqualTo(1);
        assertThat(balance()).isEqualTo(100);
        toss.verify(1, postRequestedFor(urlEqualTo(CONFIRM)));
    }

    @Test
    void 금액을_바꾸면_토스를_부르지_않는다() {
        Browser.Result result = confirm(browser, 100);
        assertThat(result.status()).isEqualTo(400);
        assertThat(result.code()).isEqualTo("AMOUNT_MISMATCH");
        toss.verify(0, postRequestedFor(urlEqualTo(CONFIRM)));
        assertThat(balance()).isEqualTo(50);
    }

    @Test
    void 카드가_거절되면_충전하지_않고_이유를_알려준다() {
        toss.stubFor(post(CONFIRM).willReturn(error(403, "REJECT_CARD_PAYMENT")));

        Browser.Result result = confirm();
        assertThat(status(result)).isEqualTo("FAILED");
        assertThat(result.body().path("message").asString()).contains("한도초과");
        assertThat(status(confirm())).isEqualTo("FAILED");
        assertThat(balance()).isEqualTo(50);
        assertThat(charges()).isZero();
        toss.verify(1, postRequestedFor(urlEqualTo(CONFIRM)));
    }

    @Test
    void 응답이_끊겨도_조회해서_승인됐으면_충전한다() {
        toss.stubFor(post(CONFIRM).willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));
        toss.stubFor(lookup().willReturn(payment("DONE")));
        assertThat(status(confirm())).isEqualTo("DONE");
        assertThat(balance()).isEqualTo(100);
    }

    @Test
    void 이미_처리된_결제라는_오류도_조회로_확인한다() {
        toss.stubFor(post(CONFIRM).willReturn(error(400, "ALREADY_PROCESSED_PAYMENT")));
        toss.stubFor(lookup().willReturn(payment("DONE")));
        assertThat(status(confirm())).isEqualTo("DONE");
        assertThat(charges()).isEqualTo(1);
    }

    @Test
    void 결과를_모르면_확인_중으로_두고_나중에_충전한다() {
        toss.stubFor(post(CONFIRM).willReturn(serverError()));
        toss.stubFor(lookup().willReturn(serverError()));
        assertThat(status(confirm())).isEqualTo("CONFIRMING");
        assertThat(balance()).isEqualTo(50);

        toss.stubFor(lookup().willReturn(payment("DONE")));
        jdbc.update("UPDATE payment_order SET confirm_started_at = NOW() - INTERVAL 2 MINUTE");
        paymentService.recheckUnknown();
        paymentService.recheckUnknown();
        assertThat(status(browser.get("/api/payments/orders/" + orderId))).isEqualTo("DONE");
        assertThat(balance()).isEqualTo(100);
    }

    @Test
    void 끝내_승인되지_않은_주문은_실패로_바뀐다() {
        toss.stubFor(post(CONFIRM).willReturn(serverError()));
        toss.stubFor(lookup().willReturn(payment("IN_PROGRESS")));
        assertThat(status(confirm())).isEqualTo("CONFIRMING");

        jdbc.update("UPDATE payment_order SET confirm_started_at = NOW() - INTERVAL 41 MINUTE");
        paymentService.recheckUnknown();
        assertThat(status(browser.get("/api/payments/orders/" + orderId))).isEqualTo("FAILED");
        assertThat(charges()).isZero();
    }

    // 카드사 앱에서 사파리로 돌아온 경우
    @Test
    void 로그인이_없어도_승인되고_주문한_회원에게_충전된다() {
        toss.stubFor(post(CONFIRM).willReturn(payment("DONE")));
        Browser.Result result = confirm(browser(), 1000);
        assertThat(status(result)).isEqualTo("DONE");
        assertThat(balance()).isEqualTo(100);
    }

    @Test
    void 남의_주문은_볼_수_없고_게스트는_충전할_수_없다() {
        Browser guest = browser();
        guest.post("/api/members/guest", null);
        assertThat(guest.get("/api/payments/orders/" + orderId).status()).isEqualTo(404);
        assertThat(guest.post("/api/payments/orders", Map.of("productCode", "credit-50")).code()).isEqualTo("MEMBER_ONLY");
        assertThat(browser().post("/api/payments/orders", Map.of("productCode", "credit-50")).status()).isEqualTo(401);
        assertThat(browser.post("/api/payments/orders", Map.of("productCode", "없음")).status()).isEqualTo(400);
        assertThat(browser.get("/api/payments/products").body().size()).isEqualTo(3);
    }
}
