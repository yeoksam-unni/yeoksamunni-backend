package com.yeoksamunni.gmskey;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.servlet.HandlerInterceptor;

// 로그인을 확인한 뒤, 이 세션에 넣어 둔 내 GMS 키를 이번 요청에 붙임
@RequiredArgsConstructor
public class GmsKeyInterceptor implements HandlerInterceptor {

    private final GmsKeyStore store;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String key = store.find(request.getSession(false));
        if (key != null) {
            request.setAttribute(CurrentGmsKey.ATTRIBUTE, key);
        }
        return true;
    }
}
