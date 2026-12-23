package com.yeoksamunni.guest;

import com.yeoksamunni.support.ApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

// 로컬: 믿는 프록시가 없음 (application.yml 기본값)
@TestPropertySource(properties = "yeoksam.guest.per-ip-per-hour=3")
class GuestIpDirectApiTest extends ApiTest {

    // 게스트 만들기. forwardedFor는 X-Forwarded-For 헤더
    private int start(String forwardedFor) {
        return browser().post("/api/members/guest", null, "X-Forwarded-For", forwardedFor).status();
    }

    @Test
    void 헤더를_매번_바꿔도_한도를_피할_수_없다() {
        for (int i = 1; i <= 3; i++) assertThat(start("1.2.3." + i)).isEqualTo(201);
        assertThat(start("1.2.3.4")).isEqualTo(429);
        assertThat(start("127.0.0.1")).isEqualTo(429);
    }
}
