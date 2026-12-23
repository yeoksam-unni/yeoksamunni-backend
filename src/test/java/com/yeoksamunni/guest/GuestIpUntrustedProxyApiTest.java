package com.yeoksamunni.guest;

import com.yeoksamunni.support.ApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

// 배포 설정이지만 caddy가 아닌 곳에서 app으로 바로 온 요청
@TestPropertySource(properties = {"yeoksam.guest.per-ip-per-hour=3",
        "server.forward-headers-strategy=native", "server.tomcat.remoteip.internal-proxies=172\\.30\\.57\\.10"})
class GuestIpUntrustedProxyApiTest extends ApiTest {

    // 게스트 만들기. forwardedFor는 X-Forwarded-For 헤더
    private int start(String forwardedFor) {
        return browser().post("/api/members/guest", null, "X-Forwarded-For", forwardedFor).status();
    }

    @Test
    void 믿는_프록시가_아니면_헤더를_무시한다() {
        for (int i = 1; i <= 3; i++) assertThat(start("1.2.3." + i)).isEqualTo(201);
        assertThat(start("1.2.3.4")).isEqualTo(429);
        assertThat(start("172.30.57.10")).isEqualTo(429);
    }
}
