package com.yeoksamunni.gmskey;

import com.yeoksamunni.common.exception.ApiException;
import com.yeoksamunni.common.exception.BadRequestException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

// 입력한 GMS 키가 되는지 가장 짧은 요청(답 1토큰)으로 확인. 키와 GMS 응답 본문은 로그와 오류 문구에 넣지 말 것
@Slf4j
@Component
public class GmsKeyChecker {

    // 줄바꿈 등이 섞이면 HTTP 클라이언트가 키가 들어간 예외를 내므로 보내기 전에 막음
    private static final Pattern FORMAT = Pattern.compile("[!-~]{20,200}");

    private final RestClient restClient;
    private final String model;

    public GmsKeyChecker(@Value("${yeoksam.gms.url}") String url, @Value("${yeoksam.gms.model}") String model) {
        this.model = model;
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(20));
        this.restClient = RestClient.builder()
                .baseUrl(url)
                .defaultHeader("anthropic-version", "2023-06-01")
                .requestFactory(new BufferingClientHttpRequestFactory(factory))     // 본문 길이(Content-Length)를 붙여서 보냄
                .build();
    }

    // 쓸 수 있는 키면 앞뒤 공백을 뺀 값을 돌려줌
    public String check(String input) {
        String key = input == null ? "" : input.strip();
        if (!FORMAT.matcher(key).matches()) {
            throw new BadRequestException("GMS 키를 다시 확인해주세요");
        }
        try {
            restClient.post().uri("/v1/messages")
                    .header("x-api-key", key)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("model", model, "max_tokens", 1,
                            "messages", List.of(Map.of("role", "user", "content", "hi"))))
                    .retrieve().toBodilessEntity();
            return key;
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            if (status == 401 || status == 403) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "GMS_KEY_INVALID", "쓸 수 없는 GMS 키예요. 키가 맞는지, 기간이 지나지 않았는지 확인해주세요.");
            }
            log.warn("GMS 키 확인 실패: HTTP {}", status);
        } catch (RestClientException e) {
            log.warn("GMS 키 확인 실패: {}", e.getClass().getSimpleName());
        }
        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "GMS_UNAVAILABLE", "GMS에서 키를 확인하지 못했어요. 잠시 후 다시 시도해주세요.");
    }
}
