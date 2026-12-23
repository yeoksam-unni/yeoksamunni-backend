package com.yeoksamunni.member.service;

import com.yeoksamunni.common.exception.ApiException;
import com.yeoksamunni.guest.GuestIpLimiter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;

// 비밀번호를 계속 넣어 보지 못하게 틀린 횟수를 10분 단위로 셈. 서버가 한 대라 메모리에 둠 (다시 켜면 초기화)
// - 같은 계정 + 같은 IP: 5번. 남이 틀려도 주인은 자기 IP에서 로그인할 수 있게 IP를 같이 봄
// - 같은 계정: 50번. IP를 바꿔 가며 시도하는 경우
// - 같은 IP: 50번. 계정을 바꿔 가며 시도하는 경우 (같은 와이파이를 여럿이 쓰는 것까지 고려한 값)
@Component
public class PasswordLimiter {

    static final int PER_ACCOUNT_AND_IP = 5;
    static final int PER_ACCOUNT = 50;
    static final int PER_IP = 50;
    private static final long WINDOW = Duration.ofMinutes(10).toMillis();

    // account나 ip가 null이면 그쪽은 가리지 않고 셈
    private record Key(String account, String ip) {
    }

    private record Window(long startedAt, int count) {
    }

    private final Map<Key, Window> windows = new HashMap<>();
    private final LongSupplier clock;

    @Autowired
    public PasswordLimiter() {
        this(System::currentTimeMillis);
    }

    PasswordLimiter(LongSupplier clock) {
        this.clock = clock;
    }

    // 비밀번호를 확인하기 전에 부름. 먼저 세어 두어야 한꺼번에 보내도 한도를 넘지 않음.
    // 이미 막힌 시도는 세지 않아서, 한 IP가 계속 두드려도 계정 전체가 막히지 않음
    public synchronized void take(String account, String address) {
        String ip = GuestIpLimiter.network(address);
        Key both = new Key(account, ip), accountOnly = new Key(account, null), ipOnly = new Key(null, ip);
        if (count(both) >= PER_ACCOUNT_AND_IP || count(accountOnly) >= PER_ACCOUNT || count(ipOnly) >= PER_IP) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "PASSWORD_LIMIT",
                    "비밀번호를 여러 번 틀려서 잠시 막아 두었어요. 10분 뒤에 다시 시도해주세요");
        }
        add(both, 1);
        add(accountOnly, 1);
        add(ipOnly, 1);
    }

    // 비밀번호가 맞았으면 틀린 횟수에서 뺌
    public synchronized void succeed(String account, String address) {
        String ip = GuestIpLimiter.network(address);
        windows.remove(new Key(account, ip));
        add(new Key(account, null), -1);
        add(new Key(null, ip), -1);
    }

    // 이메일 인증으로 비밀번호를 새로 정했으면 바로 로그인할 수 있게 함
    public synchronized void clear(String account) {
        windows.keySet().removeIf(key -> account.equals(key.account()));
    }

    @Scheduled(cron = "0 */10 * * * *")
    synchronized void deleteOld() {
        windows.values().removeIf(this::over);
    }

    private boolean over(Window window) {
        return clock.getAsLong() - window.startedAt() >= WINDOW;
    }

    private int count(Key key) {
        Window window = windows.get(key);
        return window == null || over(window) ? 0 : window.count();
    }

    private void add(Key key, int amount) {
        Window old = windows.get(key);
        if (old == null || over(old)) {
            if (amount > 0) windows.put(key, new Window(clock.getAsLong(), amount));
        } else {
            windows.put(key, new Window(old.startedAt(), Math.max(old.count() + amount, 0)));
        }
    }
}
