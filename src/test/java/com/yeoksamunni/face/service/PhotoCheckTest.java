package com.yeoksamunni.face.service;

import com.sun.net.httpserver.HttpServer;
import com.yeoksamunni.common.exception.ApiException;
import com.yeoksamunni.common.exception.BadRequestException;
import com.yeoksamunni.support.Photos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PhotoCheckTest {

    private static final String SMALL = Photos.base64("jpg", 10, 10);
    private static final String HUGE = Photos.base64("png", 2049, 10);

    // 가짜 AI 서버. 받은 요청 본문을 모아 둠
    private final List<String> received = new ArrayList<>();
    private HttpServer server;
    private AiEngineClient client;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            received.add(new String(exchange.getRequestBody().readAllBytes(), UTF_8));
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, 2);
            exchange.getResponseBody().write("{}".getBytes(UTF_8));
            exchange.close();
        });
        server.start();
        client = new AiEngineClient("http://localhost:" + server.getAddress().getPort(), "key");
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void 화면이_보내는_크기의_JPG와_PNG는_통과한다() {
        for (String format : List.of("jpg", "png")) {
            PhotoCheck.check(Photos.of(format, 2048, 2048));
            PhotoCheck.check(Photos.of(format, 1, 1));
        }
    }

    @Test
    void 가로나_세로가_크면_거절한다() {
        for (String format : List.of("jpg", "png")) {
            tooLarge(Photos.of(format, 2049, 1));
            tooLarge(Photos.of(format, 1, 2049));
        }
    }

    @Test
    void 다른_형식이나_깨진_사진은_거절한다() {
        unreadable(Photos.of("gif", 10, 10));
        unreadable(Photos.of("bmp", 10, 10));
        unreadable(new byte[0]);
        unreadable("사진".getBytes(UTF_8));
        for (String format : List.of("jpg", "png")) {
            byte[] photo = Photos.of(format, 10, 10);
            for (int length = 0; length <= 40; length++) unreadable(Arrays.copyOf(photo, length)); // 앞부분에서 잘린 파일
        }
        assertThatThrownBy(() -> PhotoCheck.check("base64가 아님")).isInstanceOf(BadRequestException.class);
    }

    // 크기를 두 번 적어서, 검사는 작은 크기를 보고 AI 서버는 큰 크기로 펼치게 하는 경우
    @Test
    void 크기가_두_번_적힌_사진은_거절한다() throws IOException {
        byte[] png = Photos.of("png", 10, 10), bigPng = Photos.of("png", 9000, 1);
        unreadable(join(Arrays.copyOf(png, 33), Arrays.copyOfRange(bigPng, 8, 33), Arrays.copyOfRange(png, 33, png.length)));

        byte[] jpg = Photos.of("jpg", 10, 10);
        int sof = 0;
        while ((jpg[sof] & 0xFF) != 0xFF || (jpg[sof + 1] & 0xFF) != 0xC0) sof++;
        int end = sof + 2 + ((jpg[sof + 2] & 0xFF) << 8 | jpg[sof + 3] & 0xFF);
        unreadable(join(Arrays.copyOf(jpg, end), Arrays.copyOfRange(jpg, sof, jpg.length)));
    }

    @Test
    void 큰_사진은_어느_길로_와도_AI_서버까지_가지_않는다() {
        List<List<Double>> landmarks = List.of(List.of(1.0, 2.0));
        List<Runnable> calls = List.of(
                () -> client.analyze(new MockMultipartFile("photo", Photos.of("png", 2049, 10))),
                () -> client.startFromChugumi(json("{'chugumi':'" + HUGE + "'}")),
                () -> client.render(json("{'image':'" + HUGE + "'}")),
                () -> client.render(json("{'image':'" + SMALL + "','regions':'" + HUGE + "'}")),
                () -> client.render(json("{'image':'" + SMALL + "','masks':{'F9_wrinkles':'" + HUGE + "'}}")),
                () -> client.faceShape(HUGE, landmarks),
                () -> client.lookalike(HUGE, landmarks, null),
                () -> client.nowMood(HUGE));
        for (Runnable call : calls) {
            assertThatThrownBy(call::run).isInstanceOfSatisfying(ApiException.class,
                    e -> assertThat(e.getCode()).isEqualTo("PHOTO_TOO_LARGE"));
        }
        assertThat(received).isEmpty();
    }

    @Test
    void 알맞은_사진은_AI_서버로_그대로_간다() {
        client.analyze(new MockMultipartFile("photo", "photo.jpg", "image/jpeg", Photos.of("jpg", 10, 10)));
        client.startFromChugumi(json("{'landmarks':[[1.25,2]]}")); // 추구미 사진은 없을 수 있음
        client.render(json("{'image':'" + SMALL + "','depth':[0.5],'edits':{'F1_jaw_lift':7.5},'masks':{}}"));
        assertThat(received).hasSize(3);
        assertThat(received.get(0)).contains("photo.jpg", "JFIF");
        assertThat(received.get(1)).isEqualTo("{\"landmarks\":[[1.25,2]]}");
        assertThat(received.get(2)).contains(SMALL, "\"F1_jaw_lift\":7.5", "\"depth\":[0.5]");
    }

    // 같은 이름이 두 번 있으면 어느 쪽을 읽는지 프로그램마다 다를 수 있어서, 검사한 값만 남겨 보냄
    @Test
    void 이름이_두_번_적힌_JSON도_검사한_값만_간다() {
        try {
            client.render(json("{'image':'" + HUGE + "','image':'" + SMALL + "'}"));
        } catch (ApiException | BadRequestException e) {
            return;
        }
        assertThat(received.getFirst()).doesNotContain(HUGE);
    }

    private static byte[] json(String text) {
        return text.replace('\'', '"').getBytes(UTF_8);
    }

    private static byte[] join(byte[]... parts) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) out.write(part);
        return out.toByteArray();
    }

    private static void tooLarge(byte[] photo) {
        assertThatThrownBy(() -> PhotoCheck.check(photo)).isInstanceOfSatisfying(ApiException.class,
                e -> assertThat(e.getCode()).isEqualTo("PHOTO_TOO_LARGE"));
    }

    private static void unreadable(byte[] photo) {
        assertThatThrownBy(() -> PhotoCheck.check(photo)).isInstanceOf(BadRequestException.class);
    }
}
