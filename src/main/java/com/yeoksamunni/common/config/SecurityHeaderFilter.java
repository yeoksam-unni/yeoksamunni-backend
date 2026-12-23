package com.yeoksamunni.common.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

// 모든 응답(화면, API, 오류)에 붙는 보안 헤더. 화면에 다른 사이트의 파일을 새로 쓰면 CSP에도 추가할 것
// (개발용 5173에는 붙지 않아서, 빌드한 화면이나 배포에서만 막힘)
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SecurityHeaderFilter extends OncePerRequestFilter {

    private static final String TOSS = " https://*.tosspayments.com https://*.toss.im"; // 충전 결제창

    private static final String CSP = String.join("; ",
            "default-src 'self'",
            "script-src 'self'" + TOSS,                                           // 화면에 끼워 넣은 코드는 실행되지 않음
            "style-src 'self' 'unsafe-inline' https://cdn.jsdelivr.net" + TOSS,   // 글꼴(Pretendard). 결제창 코드가 스타일을 끼워 넣음
            "font-src 'self' https://cdn.jsdelivr.net" + TOSS,
            "img-src 'self' data: blob:" + TOSS,                                  // 얼굴 사진은 data:와 blob:
            "connect-src 'self'" + TOSS,
            "frame-src" + TOSS,
            "form-action 'self' https:",                                          // 결제창이 카드사로 넘어갈 수 있음
            "object-src 'none'",
            "base-uri 'self'",
            "frame-ancestors 'none'");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader("Content-Security-Policy", CSP);
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
        response.setHeader("Permissions-Policy", "camera=(self), microphone=(), geolocation=()");
        if (request.isSecure()) { // https로 들어온 요청 (배포에서는 caddy가 알려줌)
            response.setHeader("Strict-Transport-Security", "max-age=31536000");
        }
        chain.doFilter(request, response);
    }
}
