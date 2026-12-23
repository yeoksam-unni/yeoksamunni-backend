package com.yeoksamunni.config;

import com.yeoksamunni.support.ApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

// 배포처럼 믿는 프록시(여기서는 테스트 자신)가 https로 들어왔다고 알려주는 상황
@TestPropertySource(properties = {"server.forward-headers-strategy=native",
        "server.tomcat.remoteip.internal-proxies=127\\.0\\.0\\.1|0:0:0:0:0:0:0:1|::1"})
class SecurityHeaderApiTest extends ApiTest {

    @Test
    void 정상_응답과_오류에_모두_보안_헤더가_붙는다() throws Exception {
        for (String path : new String[]{"/api/health", "/api/members/me", "/none"}) {
            HttpHeaders headers = get(path, "https");
            assertThat(value(headers, "Content-Security-Policy"))
                    .contains("default-src 'self'", "frame-ancestors 'none'").doesNotContain("script-src 'self' 'unsafe-inline'");
            assertThat(value(headers, "X-Content-Type-Options")).isEqualTo("nosniff");
            assertThat(value(headers, "X-Frame-Options")).isEqualTo("DENY");
            assertThat(value(headers, "Referrer-Policy")).isEqualTo("strict-origin-when-cross-origin");
            assertThat(value(headers, "Permissions-Policy")).startsWith("camera=(self)");
            assertThat(value(headers, "Strict-Transport-Security")).isEqualTo("max-age=31536000");
        }
    }

    @Test
    void http로_열면_HSTS를_붙이지_않는다() throws Exception {
        assertThat(get("/api/health", "http").firstValue("Strict-Transport-Security")).isEmpty();
    }

    private HttpHeaders get(String path, String proto) throws Exception {
        return HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("X-Forwarded-For", "203.0.113.5").header("X-Forwarded-Proto", proto).build(),
                HttpResponse.BodyHandlers.ofString()).headers();
    }

    private static String value(HttpHeaders headers, String name) {
        assertThat(headers.allValues(name)).as(name).hasSize(1);
        return headers.firstValue(name).orElseThrow();
    }
}
