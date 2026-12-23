package com.yeoksamunni.payment;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

// 토스페이먼츠 API 호출 (테스트 모드만). 키는 로그와 오류 문구에 넣지 말 것
@Slf4j
@Component
public class TossClient {

    // 4xx지만 승인이 거절됐다고 단정할 수 없는 오류
    private static final Set<String> UNKNOWN = Set.of(
            "ALREADY_PROCESSED_PAYMENT", "PROVIDER_ERROR", "IDEMPOTENT_REQUEST_PROCESSING", "TOO_MANY_REQUESTS");

    @Getter
    private final String clientKey;
    private final RestClient restClient;

    public TossClient(@Value("${yeoksam.toss.url}") String url,
                      @Value("${yeoksam.toss.client-key}") String clientKey,
                      @Value("${yeoksam.toss.secret-key}") String secretKey) {
        this.clientKey = clientKey.strip();
        String secret = secretKey.strip();
        if (!this.clientKey.isEmpty() || !secret.isEmpty()) {
            checkTestKey("TOSS_CLIENT_KEY", this.clientKey, "test_gck_");
            checkTestKey("TOSS_SECRET_KEY", secret, "test_gsk_");
        }

        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(30));
        this.restClient = RestClient.builder()
                .baseUrl(url)
                .defaultHeaders(headers -> headers.setBasicAuth(secret, ""))     // 시크릿 키 뒤에 ':'만 붙이는 방식
                .requestFactory(new BufferingClientHttpRequestFactory(factory))     // 본문 길이(Content-Length)를 붙여서 보냄
                .build();
    }

    // 실제 결제 키(live_)나 구버전 결제창 키(test_ck_, test_sk_)면 서버를 켜지 않음
    private static void checkTestKey(String name, String key, String prefix) {
        if (!key.startsWith(prefix)) {
            throw new IllegalStateException(name + "는 " + prefix + "로 시작하는 토스 '주문서형, 결제창형 연동' 테스트 키여야 해요 (예전 test_ck_, test_sk_ 키는 쓸 수 없어요). "
                    + "결제를 쓰지 않으려면 TOSS_CLIENT_KEY와 TOSS_SECRET_KEY를 둘 다 비워두세요.");
        }
    }

    // 키를 넣지 않았으면 충전만 막힘
    public boolean enabled() {
        return !clientKey.isEmpty();
    }

    public TossPayment confirm(String paymentKey, String orderId, int amount) {
        return call(() -> restClient.post().uri("/v1/payments/confirm")
                .header("Idempotency-Key", orderId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("paymentKey", paymentKey, "orderId", orderId, "amount", amount))
                .retrieve().body(TossPayment.class));
    }

    // 결제한 적이 없는 주문이면 rejected인 TossException (404)
    public TossPayment find(String orderId) {
        return call(() -> restClient.get().uri("/v1/payments/orders/{orderId}", orderId)
                .retrieve().body(TossPayment.class));
    }

    private static TossPayment call(Supplier<TossPayment> request) {
        try {
            TossPayment payment = request.get();
            if (payment == null) {
                throw new TossException("EMPTY_RESPONSE", "토스 응답이 비어 있음", false);
            }
            return payment;
        } catch (RestClientResponseException e) {
            Map<?, ?> body = errorBody(e);
            String code = body.get("code") instanceof String c ? c : "HTTP_" + e.getStatusCode().value();
            String message = body.get("message") instanceof String m ? m : "결제를 승인하지 못했어요.";
            log.warn("토스 오류 {} {}", e.getStatusCode().value(), code);
            throw new TossException(code, message, e.getStatusCode().is4xxClientError() && !UNKNOWN.contains(code));
        } catch (RestClientException e) {
            log.warn("토스에 연결하지 못했거나 응답을 읽지 못함", e);      // 예외에 키는 들어 있지 않음 (헤더로만 보냄)
            throw new TossException("NO_RESPONSE", "토스 응답을 받지 못함", false);
        }
    }

    // 오류 형식: {"code": "...", "message": "..."}
    private static Map<?, ?> errorBody(RestClientResponseException e) {
        try {
            Map<?, ?> body = e.getResponseBodyAs(Map.class);
            return body == null ? Map.of() : body;
        } catch (RuntimeException notJson) {
            return Map.of();
        }
    }
}
