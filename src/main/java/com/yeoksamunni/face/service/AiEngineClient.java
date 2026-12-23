package com.yeoksamunni.face.service;

import com.yeoksamunni.common.exception.AiEngineException;
import com.yeoksamunni.common.exception.BadRequestException;
import com.yeoksamunni.face.dto.*;
import com.yeoksamunni.gmskey.CurrentGmsKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Python AI 서버(yeoksamunni-AI의 engine_server.py) 호출
@Component
public class AiEngineClient {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final RestClient restClient;

    public AiEngineClient(@Value("${yeoksam.engine.url}") String url,
                          @Value("${yeoksam.engine.key}") String key) {
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1) // uvicorn은 HTTP/2를 지원하지 않음
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(60));

        this.restClient = RestClient.builder()
                .baseUrl(url)
                .defaultHeader("X-Engine-Key", key)
                .requestFactory(factory)
                .build();
    }

    public byte[] analyze(MultipartFile photo) {
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("photo", photo.getResource());
        try {
            PhotoCheck.check(photo.getBytes());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return post("/analyze", MediaType.MULTIPART_FORM_DATA, form, byte[].class);
    }

    // image: 원본, regions: 부위 그림, masks: 필터마다 칠한 곳 (모두 base64 사진)
    public byte[] render(byte[] json) {
        JsonNode body = read(json);
        checkPhoto(body.path("image"));
        checkPhoto(body.path("regions"));
        body.path("masks").forEach(AiEngineClient::checkPhoto);
        return post("/render", body, byte[].class);
    }

    // 추구미 사진과 비슷해지는 필터 강도
    public byte[] startFromChugumi(byte[] json) {
        JsonNode body = read(json);
        checkPhoto(body.path("chugumi"));
        return post("/chugumi/start", body, byte[].class);
    }

    // 받은 글자를 그대로 넘기지 않고 읽은 결과를 넘김. 같은 이름이 두 번 적힌 JSON으로 검사를 피하지 못하게
    private static JsonNode read(byte[] json) {
        try {
            return JSON.readTree(json);
        } catch (JacksonException e) {
            throw new BadRequestException("요청 형식을 확인해주세요");
        }
    }

    private static void checkPhoto(JsonNode photo) {
        if (photo.isString()) {
            PhotoCheck.check(photo.asString());
        }
    }

    public AiFaceShape faceShape(String image, List<List<Double>> landmarks) {
        PhotoCheck.check(image);
        return post("/face-shape", Map.of("image", image, "landmarks", landmarks), AiFaceShape.class);
    }

    // 닮은 연예인 (ArcFace). /face-shape와 같은 값 + 성별(F/M, null이면 전체에서 찾음)
    public AiLookalike lookalike(String image, List<List<Double>> landmarks, String gender) {
        PhotoCheck.check(image);
        Map<String, Object> body = new HashMap<>();
        body.put("image", image);
        body.put("landmarks", landmarks);
        body.put("gender", gender);
        return post("/lookalike", body, AiLookalike.class);
    }

    // 원본 사진이 외부 AI(Claude)로 전송되므로 동의를 받은 뒤에만 호출
    public AiMood nowMood(String image) {
        PhotoCheck.check(image);
        return postLlm("/mood/now", Map.of("image", image), AiMood.class);
    }

    // types가 null이면 AI가 편집 내용을 보고 분위기를 정함
    public AiMood pursuitMood(Map<String, BigDecimal> edits, List<String> types) {
        Map<String, Object> body = new HashMap<>();
        body.put("edits", edits);
        body.put("types", types);
        return postLlm("/mood/pursuit", body, AiMood.class);
    }

    public AiReport report(Map<String, BigDecimal> edits, Map<String, BigDecimal> areas, String preference,
                           List<String> pursuit, String faceShape) {
        Map<String, Object> body = new HashMap<>();
        body.put("edits", edits);
        body.put("areas", areas);
        body.put("preference", preference);
        body.put("pursuit", pursuit);
        body.put("face_shape", faceShape);
        return postLlm("/report", body, AiReport.class);
    }

    // history: 직전 대화 [{question, answer}] (오래된 것부터)
    // report: 이 대화가 붙은 리포트 {pursuit_types, pursuit_line, now_mood, face_shape, edits, recommendations} (없으면 null)
    public AiAnswer ask(String question, Long procedureId, List<Map<String, String>> history, Map<String, Object> report) {
        Map<String, Object> body = new HashMap<>();
        body.put("question", question);
        body.put("procedure_id", procedureId);
        body.put("history", history);
        body.put("report", report);
        return postLlm("/rag/ask", body, AiAnswer.class);
    }

    // chat: [{question, status, procedure_ids}]
    public AiQuestions clinicQuestions(List<Map<String, Object>> chat) {
        return postLlm("/report/questions", Map.of("chat", chat), AiQuestions.class);
    }

    private <T> T post(String path, Object body, Class<T> type) {
        return post(path, MediaType.APPLICATION_JSON, body, type);
    }

    private <T> T post(String path, MediaType contentType, Object body, Class<T> type) {
        return post(path, contentType, body, type, null);
    }

    // Claude를 부르는 기능. 내 GMS 키가 있으면 같이 보냄 (키가 필요 없는 분석·보정에는 보내지 않음)
    private <T> T postLlm(String path, Object body, Class<T> type) {
        return post(path, MediaType.APPLICATION_JSON, body, type, CurrentGmsKey.get());
    }

    private <T> T post(String path, MediaType contentType, Object body, Class<T> type, String gmsKey) {
        try {
            RestClient.RequestBodySpec request = restClient.post().uri(path).contentType(contentType);
            if (gmsKey != null) {
                request.header("X-GMS-Key", gmsKey);
            }
            return request.body(body).retrieve().body(type);
        } catch (RestClientResponseException e) {
            // 얼굴이 없음(422), 사진을 못 읽음(400), 용량 초과(413)는 AI 서버의 안내 문구를 그대로 보여줌
            int status = e.getStatusCode().value();
            if (status == 400 || status == 413 || status == 422) {
                String detail = detail(e);
                throw new AiEngineException(HttpStatus.valueOf(status), gmsKey == null ? detail : detail.replace(gmsKey, "***"));
            }
            throw new AiEngineException(HttpStatus.SERVICE_UNAVAILABLE, "AI 서버에서 오류가 났어요. 잠시 후 다시 시도해주세요.");
        } catch (RestClientException e) {
            throw new AiEngineException(HttpStatus.SERVICE_UNAVAILABLE, "AI 서버에 연결하지 못했어요. AI 서버가 켜져 있는지 확인해주세요.");
        }
    }

    // FastAPI 오류 형식: {"detail": "문구"}
    private String detail(RestClientResponseException e) {
        Map<?, ?> body = e.getResponseBodyAs(Map.class);
        return body != null && body.get("detail") instanceof String message ? message : "사진을 처리하지 못했어요.";
    }
}
