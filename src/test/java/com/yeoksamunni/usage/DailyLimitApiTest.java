package com.yeoksamunni.usage;

import com.yeoksamunni.common.exception.AiEngineException;
import com.yeoksamunni.support.ApiTest;
import com.yeoksamunni.support.Browser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.Map;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DailyLimitApiTest extends ApiTest {

    private static final String CHUGUMI = "/api/faces/chugumi";
    private static final String RENDER = "/api/faces/render";
    private static final Map<String, Object> BODY = Map.of("landmarks", 1);

    @Autowired
    DailyLimitProperties properties;
    @Autowired
    RequestMappingHandlerMapping requestMappingHandlerMapping;

    private Browser member;

    @BeforeEach
    void join() {
        member = browser();
        signup(member, newEmail());
        when(aiEngineClient.startFromChugumi(any())).thenReturn("{}".getBytes());
        when(aiEngineClient.render(any())).thenReturn("{}".getBytes());
    }

    @Test
    void 한꺼번에_보내도_하루_한도까지만_AI를_부르고_다음_날_풀린다() {
        int limit = properties.limits().get(DailyFeature.CHUGUMI);
        long passed = IntStream.range(0, limit + 20).parallel()
                .filter(i -> member.post(CHUGUMI, BODY).status() == 200).count();
        assertThat(passed).isEqualTo(limit);
        verify(aiEngineClient, times(limit)).startFromChugumi(any());

        Browser.Result blocked = member.post("/api/faces/%63hugumi", BODY); // 주소를 바꿔 적어도 같음
        assertThat(blocked.status()).isEqualTo(429);
        assertThat(blocked.code()).isEqualTo("AI_DAILY_LIMIT");
        assertThat(member.post(RENDER, BODY).status()).isEqualTo(200); // 기능마다 따로 셈

        Browser other = browser(); // 다른 사람은 상관없음 (IP가 같아도)
        signup(other, newEmail());
        assertThat(other.post(CHUGUMI, BODY).status()).isEqualTo(200);

        jdbc.update("UPDATE daily_usage SET used_date = used_date - INTERVAL 1 DAY");
        assertThat(member.post(CHUGUMI, BODY).status()).isEqualTo(200);
        assertThat(count("SELECT MIN(used) FROM daily_usage WHERE feature = 'CHUGUMI'")).isEqualTo(1);
    }

    @Test
    void 서버_문제로_실패하면_횟수를_돌려주고_사진_문제면_그대로_센다() {
        when(aiEngineClient.startFromChugumi(any()))
                .thenThrow(new AiEngineException(HttpStatus.SERVICE_UNAVAILABLE, "꺼짐"))
                .thenThrow(new AiEngineException(HttpStatus.UNPROCESSABLE_CONTENT, "얼굴 없음"));
        assertThat(member.post(CHUGUMI, BODY).status()).isEqualTo(503);
        assertThat(count("SELECT used FROM daily_usage")).isZero();
        assertThat(member.post(CHUGUMI, BODY).status()).isEqualTo(422);
        assertThat(count("SELECT used FROM daily_usage")).isEqualTo(1);
    }

    @Test
    void 게스트의_보정도_센다() {
        Browser guest = browser();
        guest.post("/api/members/guest", null);
        assertThat(guest.post(RENDER, BODY).status()).isEqualTo(200);
        jdbc.update("UPDATE daily_usage SET used = ?", properties.limits().get(DailyFeature.RENDER));
        assertThat(guest.post(RENDER, BODY).code()).isEqualTo("AI_DAILY_LIMIT");
    }

    @Test
    void 모든_기능에_한도가_있고_주소가_실제_컨트롤러에_있다() {
        assertThat(properties.limits()).containsOnlyKeys(DailyFeature.values());
        for (DailyFeature feature : DailyFeature.values()) {
            assertThat(requestMappingHandlerMapping.getHandlerMethods().keySet()).as(feature.name()).anyMatch(info ->
                    info.getPatternValues().contains(feature.getPath())
                            && info.getMethodsCondition().getMethods().stream()
                            .anyMatch(m -> m.asHttpMethod().equals(HttpMethod.valueOf(feature.getMethod()))));
        }
    }
}
