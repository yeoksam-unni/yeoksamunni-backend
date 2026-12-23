package com.yeoksamunni.support;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

// 쿠키를 기억하는 테스트용 브라우저
public class Browser {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final CookieManager cookies = new CookieManager();
    private final HttpClient http = HttpClient.newBuilder().cookieHandler(cookies).connectTimeout(java.time.Duration.ofSeconds(5)).build();
    private final int port;

    public Browser(int port) {
        this.port = port;
    }

    public record Result(int status, JsonNode body, List<String> setCookies) {
        public String code() {
            return body == null ? null : body.path("code").asString();
        }
    }

    public Result get(String path) {
        return send("GET", path, null);
    }

    public Result post(String path, Object body, String... headers) {
        return send("POST", path, body, headers);
    }

    public String sessionCookie() {
        return cookies.getCookieStore().getCookies().stream()
                .filter(c -> c.getName().equals("JSESSIONID")).map(c -> c.getValue()).findFirst().orElse(null);
    }

    public Result send(String method, String path, Object body, String... headers) {
        try {
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                    .header("Content-Type", "application/json")
                    .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                            : HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body)));
            if (headers.length > 0) {
                request.headers(headers);
            }
            HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
            return new Result(response.statusCode(),
                    response.body().isBlank() ? null : JSON.readTree(response.body()),
                    response.headers().allValues("Set-Cookie"));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
