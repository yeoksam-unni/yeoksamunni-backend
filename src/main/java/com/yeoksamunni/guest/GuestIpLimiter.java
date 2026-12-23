package com.yeoksamunni.guest;

import com.yeoksamunni.common.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// 한 IP가 게스트를 계속 새로 만들어서 AI 횟수 제한을 피하지 못하게 함. 서버가 한 대라 메모리에 셈
@Component
@RequiredArgsConstructor
public class GuestIpLimiter {

    private static final long HOUR = Duration.ofHours(1).toMillis();

    private record Window(long startedAt, int count) {
        boolean over(long now) {
            return now - startedAt >= HOUR;
        }
    }

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final GuestProperties properties;

    public void take(String ip) {
        long now = System.currentTimeMillis();
        Window window = windows.compute(network(ip), (key, old) ->
                old == null || old.over(now) ? new Window(now, 1) : new Window(old.startedAt(), old.count() + 1));
        if (window.count() > properties.perIpPerHour()) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "GUEST_IP_LIMIT",
                    "지금은 둘러보기를 시작할 수 없어요. 잠시 후 다시 시도하거나 회원가입해주세요");
        }
    }

    @Scheduled(cron = "0 40 * * * *")
    void deleteOld() {
        long now = System.currentTimeMillis();
        windows.values().removeIf(window -> window.over(now));
    }

    // IPv6는 한 사람이 /64 대역 전체를 쓰므로 앞 64비트로 묶음. ip는 접속 주소라 이름 조회는 일어나지 않음
    public static String network(String ip) {
        try {
            InetAddress address = InetAddress.getByName(ip);
            return address instanceof Inet6Address
                    ? Arrays.toString(Arrays.copyOf(address.getAddress(), 8)) : address.getHostAddress();
        } catch (UnknownHostException e) {
            return ip;
        }
    }
}
