package com.yeoksamunni.guest;

import com.yeoksamunni.support.ApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

// 배포: 이 테스트에서는 localhost가 caddy 역할
@TestPropertySource(properties = {"yeoksam.guest.per-ip-per-hour=3",
        "server.forward-headers-strategy=native", "server.tomcat.remoteip.internal-proxies=127\\.0\\.0\\.1|0:0:0:0:0:0:0:1"})
class GuestIpTrustedProxyApiTest extends ApiTest {

    // 게스트 만들기. forwardedFor는 X-Forwarded-For 헤더
    private int start(String forwardedFor) {
        return browser().post("/api/members/guest", null, "X-Forwarded-For", forwardedFor).status();
    }

    @Test
    void 프록시가_알려준_주소마다_따로_센다() {
        for (int i = 0; i < 3; i++) assertThat(start("203.0.113.1")).isEqualTo(201);
        assertThat(start("203.0.113.1")).isEqualTo(429);
        assertThat(start("203.0.113.2")).isEqualTo(201);
    }

    // 접속자가 헤더를 미리 넣어 보내면 "위조한 값, 실제 주소"가 됨. 맨 뒤의 실제 주소로 세야 함
    @Test
    void 앞에_위조한_주소를_붙여도_실제_주소로_센다() {
        for (int i = 1; i <= 3; i++) assertThat(start("9.9.9." + i + ", 203.0.113.7")).isEqualTo(201);
        assertThat(start("9.9.9.4, 203.0.113.7")).isEqualTo(429);
    }

    @Test
    void IPv6는_64비트_대역으로_묶어서_센다() {
        for (int i = 1; i <= 3; i++) assertThat(start("2001:db8:1:1::" + i)).isEqualTo(201);
        assertThat(start("2001:db8:1:1:abcd::9")).isEqualTo(429);
        assertThat(start("2001:db8:1:2::1")).isEqualTo(201);
    }
}
