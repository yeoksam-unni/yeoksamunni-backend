package com.yeoksamunni.guest;

import com.yeoksamunni.common.exception.AiEngineException;
import com.yeoksamunni.face.dto.AiMood;
import com.yeoksamunni.face.dto.AiReport;
import com.yeoksamunni.support.ApiTest;
import com.yeoksamunni.support.Browser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import static com.yeoksamunni.auth.dto.EmailPurpose.SIGNUP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GuestApiTest extends ApiTest {

    private static final Map<String, Object> REPORT = Map.of(
            "edits", List.of(Map.of("filterCode", "F1_jaw_lift", "strength", 5)), "budget", "EFFECT", "title", "게스트 리포트");
    private static final Map<String, Object> SCHEDULE = Map.of("title", "상담", "scheduledAt", "2027-01-05T14:00:00");

    @Autowired
    GuestService guestService;
    @Autowired
    RequestMappingHandlerMapping requestMappingHandlerMapping;

    private Browser guest;
    private long guestId;

    @BeforeEach
    void start() {
        guest = browser();
        Browser.Result result = guest.post("/api/members/guest", null);
        assertThat(result.status()).isEqualTo(201);
        assertThat(result.body().path("guest").asBoolean()).isTrue();
        guestId = result.body().path("id").asLong();

        when(aiEngineClient.pursuitMood(any(), any())).thenReturn(new AiMood("맑은 느낌", List.of("청순"), "ai"));
        when(aiEngineClient.report(any(), any(), any(), any(), any())).thenReturn(new AiReport(List.of(), Map.of(), "요약"));
    }

    @Test
    void 게스트가_가입하면_리포트와_일정이_그대로_남는다() {
        long reportId = guest.post("/api/reports", REPORT).body().path("id").asLong();
        assertThat(guest.post("/api/schedules", SCHEDULE).status()).isLessThan(300);
        String email = newEmail();
        String before = guest.sessionCookie();

        Browser.Result joined = signup(guest, email);
        assertThat(joined.status()).isEqualTo(201);
        assertThat(joined.body().path("id").asLong()).isEqualTo(guestId);
        assertThat(joined.body().path("guest").asBoolean()).isFalse();
        assertThat(guest.sessionCookie()).isNotEqualTo(before);
        assertThat(jdbc.queryForObject("SELECT phone FROM member WHERE id = ?", String.class, guestId)).isEqualTo("01012345678");

        // 다른 기기에서 로그인해도 보임
        Browser other = browser();
        assertThat(other.post("/api/members/login", loginForm(email, PASSWORD)).status()).isEqualTo(200);
        for (Browser browser : List.of(guest, other)) {
            assertThat(browser.get("/api/reports/" + reportId).body().path("title").asString()).isEqualTo("게스트 리포트");
            assertThat(browser.get("/api/schedules?month=2027-01").body().size()).isEqualTo(1);
        }
        assertThat(count("SELECT COUNT(*) FROM member")).isEqualTo(1);

        // 정식 회원이라 횟수 제한이 없고 정리 대상도 아님
        for (int i = 0; i < 3; i++) assertThat(guest.post("/api/reports", REPORT).status()).isEqualTo(201);
        jdbc.update("UPDATE member SET created_at = NOW() - INTERVAL 3 DAY");
        guestService.deleteOld();
        assertThat(guest.get("/api/members/me").status()).isEqualTo(200);
    }

    @Test
    void 이미_가입된_메일로는_전환되지_않고_게스트로_남는다() {
        String email = newEmail();
        verifyEmail(guest, email, SIGNUP);
        signupElsewhere(email);

        assertThat(guest.post("/api/members/signup", signupForm()).code()).isEqualTo("DUPLICATE_EMAIL");
        assertThat(count("SELECT is_guest FROM member WHERE id = ?", guestId)).isEqualTo(1);
    }

    // 인증을 마친 뒤, 가입하기 전에 다른 곳에서 먼저 가입한 상황
    private void signupElsewhere(String email) {
        jdbc.update("INSERT INTO member (email, password, nickname, gender) VALUES (?, 'x', '먼저', 'F')", email);
    }

    @Test
    void 리포트는_두_번까지만_만들_수_있다() {
        for (int i = 0; i < 2; i++) assertThat(guest.post("/api/reports", REPORT).status()).isEqualTo(201);
        Browser.Result blocked = guest.post("/api/reports", REPORT);
        assertThat(blocked.code()).isEqualTo("GUEST_LIMIT");
        assertThat(blocked.body().path("message").asString())
                .isEqualTo("리포트 만들기 기능은 게스트로 2번까지 쓸 수 있어요. 가입하면 계속 쓸 수 있어요");
        assertThat(guest.post("/api/%72eports", REPORT).code()).isEqualTo("GUEST_LIMIT"); // 주소를 바꿔 적어도 같음
        verify(aiEngineClient, times(2)).report(any(), any(), any(), any(), any());
    }

    @Test
    void 동시에_스무_번_보내도_두_번만_통과한다() throws Exception {
        try (ExecutorService pool = Executors.newFixedThreadPool(20)) {
            List<Future<Integer>> futures = pool.invokeAll(IntStream.range(0, 20)
                    .<java.util.concurrent.Callable<Integer>>mapToObj(i -> () -> guest.post("/api/reports", REPORT).status()).toList());
            List<Integer> results = new java.util.ArrayList<>();
            for (Future<Integer> future : futures) results.add(future.get());
            assertThat(results).filteredOn(s -> s == 201).hasSize(2);
            assertThat(results).filteredOn(s -> s == 403).hasSize(18);
        }
    }

    @Test
    void AI가_실패하면_횟수를_돌려준다() {
        when(aiEngineClient.report(any(), any(), any(), any(), any()))
                .thenThrow(new AiEngineException(HttpStatus.SERVICE_UNAVAILABLE, "꺼짐"));
        assertThat(guest.post("/api/reports", REPORT).status()).isEqualTo(503);
        assertThat(count("SELECT used FROM guest_usage WHERE member_id = ? AND feature = 'REPORT'", guestId)).isZero();
    }

    @Test
    void 수다방은_읽기만_된다() {
        assertThat(guest.get("/api/posts").status()).isEqualTo(200);
        for (Map<String, Object> body : List.<Map<String, Object>>of(
                Map.of("title", "글", "content", "내용"), Map.of("board", "TALK", "title", "글", "content", "내용"))) {
            Browser.Result blocked = guest.post("/api/posts", body);
            assertThat(blocked.status()).isEqualTo(403);
            assertThat(blocked.code()).isEqualTo("MEMBER_ONLY");
            assertThat(guest.post("/api/%70osts", body).code()).isEqualTo("MEMBER_ONLY"); // 주소를 바꿔 적어도 같음
        }
        // 없는 게시판
        assertThat(guest.post("/api/posts", Map.of("board", "NOTICE", "title", "글", "content", "내용")).status()).isEqualTo(400);
        assertThat(count("SELECT COUNT(*) FROM post")).isZero();
    }

    @Test
    void 발표_질문함에는_쓰고_지울_수_있다() {
        long id = question(guest);
        assertThat(guest.get("/api/posts").body().path("posts").size()).isZero();           // 수다방에는 섞이지 않음
        assertThat(guest.get("/api/posts?board=QUESTION").body().path("posts").size()).isEqualTo(1);
        assertThat(guest.get("/api/posts?mine=true").body().path("posts").size()).isEqualTo(1);

        // 고치면서 수다방으로 옮길 수 없음
        Browser.Result edited = guest.send("PUT", "/api/posts/" + id, Map.of("board", "TALK", "title", "고침", "content", "고침"));
        assertThat(edited.status()).isEqualTo(200);
        assertThat(edited.body().path("post").path("board").asString()).isEqualTo("QUESTION");

        assertThat(guest.post("/api/posts/" + id + "/comments", Map.of("content", "댓글")).code()).isEqualTo("MEMBER_ONLY");
        assertThat(guest.send("DELETE", "/api/posts/" + id, null).status()).isEqualTo(204);
        assertThat(count("SELECT COUNT(*) FROM post")).isZero();
    }

    @Test
    void 남의_질문이나_수다방_글은_고치거나_지울_수_없다() {
        Browser member = browser();
        signup(member, newEmail());
        long theirQuestion = question(member);
        long talk = member.post("/api/posts", Map.of("title", "글", "content", "내용")).body().path("post").path("id").asLong();

        Map<String, Object> body = Map.of("board", "QUESTION", "title", "바꿈", "content", "바꿈");
        assertThat(guest.send("PUT", "/api/posts/" + theirQuestion, body).status()).isEqualTo(404);
        assertThat(guest.send("PUT", "/api/posts/" + talk, body).code()).isEqualTo("MEMBER_ONLY");
        assertThat(guest.send("DELETE", "/api/posts/" + theirQuestion, null).status()).isEqualTo(404);
        assertThat(guest.send("DELETE", "/api/posts/" + talk, null).status()).isEqualTo(404);
        assertThat(count("SELECT COUNT(*) FROM post WHERE title <> '바꿈'")).isEqualTo(2);
    }

    private static long question(Browser browser) {
        Browser.Result result = browser.post("/api/posts", Map.of("board", "QUESTION", "title", "질문", "content", "궁금해요"));
        assertThat(result.status()).isEqualTo(201);
        return result.body().path("post").path("id").asLong();
    }

    @Test
    void 하루가_지나면_못_쓰고_그_뒤에_지워진다() {
        guest.post("/api/reports", REPORT);
        jdbc.update("UPDATE member SET created_at = NOW() - INTERVAL 1441 MINUTE WHERE id = ?", guestId);
        assertThat(guest.get("/api/members/me").status()).isEqualTo(401);
        guestService.deleteOld();
        assertThat(count("SELECT COUNT(*) FROM member WHERE id = ?", guestId)).isEqualTo(1);

        jdbc.update("UPDATE member SET created_at = NOW() - INTERVAL 26 HOUR WHERE id = ?", guestId);
        guestService.deleteOld();
        assertThat(count("SELECT COUNT(*) FROM member WHERE id = ?", guestId)).isZero();
        assertThat(count("SELECT COUNT(*) FROM report WHERE member_id = ?", guestId)).isZero();
    }

    @Test
    void 횟수를_세는_주소가_실제_컨트롤러에_있다() {
        for (GuestFeature feature : GuestFeature.values()) {
            assertThat(requestMappingHandlerMapping.getHandlerMethods().keySet()).as(feature.name()).anyMatch(info ->
                    info.getPatternValues().contains(feature.getPath())
                            && info.getMethodsCondition().getMethods().stream()
                            .anyMatch(m -> m.asHttpMethod().equals(HttpMethod.valueOf(feature.getMethod()))));
        }
    }
}
