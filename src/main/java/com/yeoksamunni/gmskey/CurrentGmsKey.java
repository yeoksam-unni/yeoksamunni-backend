package com.yeoksamunni.gmskey;

import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import java.util.function.Supplier;

// 지금 요청이 쓸 내 GMS 키. 요청을 시작할 때 한 번만 정해서(GmsKeyInterceptor) 가격과 AI 호출이 항상 같은 키를 봄
public final class CurrentGmsKey {

    static final String ATTRIBUTE = CurrentGmsKey.class.getName();

    private static final ThreadLocal<String> CARRIED = new ThreadLocal<>();

    private CurrentGmsKey() {
    }

    // 없으면 null (서버 키로 호출하고 크레딧을 차감)
    public static String get() {
        String carried = CARRIED.get();
        if (carried != null) {
            return carried;
        }
        RequestAttributes request = RequestContextHolder.getRequestAttributes();
        return request == null ? null : (String) request.getAttribute(ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
    }

    // 다른 스레드에서 할 일에 키를 같이 넘김. 요청 스레드에서 불러야 함
    public static <T> Supplier<T> carry(Supplier<T> action) {
        String key = get();
        return () -> {
            CARRIED.set(key);
            try {
                return action.get();
            } finally {
                CARRIED.remove();       // 스레드를 다시 쓰는 다른 요청에 남지 않게
            }
        };
    }
}
