package com.yeoksamunni.gmskey;

import com.yeoksamunni.common.interceptor.LoginInterceptor;
import com.yeoksamunni.member.dto.MemberResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

// 내 GMS 키를 서버 메모리에만 둠. 세션 값은 MySQL(SPRING_SESSION_ATTRIBUTES)에 저장되므로 세션에는 키 대신 임의의 번호만 넣음
// 서버를 다시 켜면 사라짐
@Component
public class GmsKeyStore {

    static final String SESSION_KEY_ID = "gmsKeyId";
    private static final long IDLE_MS = Duration.ofDays(1).toMillis();      // 이만큼 안 쓰면 지움

    private final Map<String, Entry> entries = new ConcurrentHashMap<>();

    private static final class Entry {
        private final Long memberId;
        private final String key;
        private volatile long usedAt = System.currentTimeMillis();

        private Entry(Long memberId, String key) {
            this.memberId = memberId;
            this.key = key;
        }

        private boolean expired() {
            return System.currentTimeMillis() - usedAt >= IDLE_MS;
        }
    }

    public void save(HttpSession session, Long memberId, String key) {
        remove(session);
        String id = UUID.randomUUID().toString();
        entries.put(id, new Entry(memberId, key));
        session.setAttribute(SESSION_KEY_ID, id);
    }

    // 이 세션의 키. 없거나, 오래됐거나, 다른 회원이 넣은 것이면 null
    public String find(HttpSession session) {
        if (session == null || !(session.getAttribute(SESSION_KEY_ID) instanceof String id)) {
            return null;
        }
        Entry entry = entries.get(id);
        if (entry == null || entry.expired()
                || !(session.getAttribute(LoginInterceptor.LOGIN_MEMBER) instanceof MemberResponse member)
                || !entry.memberId.equals(member.getId())) {
            return null;
        }
        entry.usedAt = System.currentTimeMillis();
        return entry.key;
    }

    // 직접 삭제, 로그아웃, 다른 계정으로 로그인
    public void remove(HttpSession session) {
        if (session != null && session.getAttribute(SESSION_KEY_ID) instanceof String id) {
            entries.remove(id);
            session.removeAttribute(SESSION_KEY_ID);
        }
    }

    // 탈퇴: 다른 기기에서 넣은 키까지
    public void removeMember(Long memberId) {
        entries.values().removeIf(entry -> entry.memberId.equals(memberId));
    }

    @Scheduled(fixedDelay = 600_000, initialDelay = 600_000)
    void removeExpired() {
        entries.values().removeIf(Entry::expired);
    }
}
