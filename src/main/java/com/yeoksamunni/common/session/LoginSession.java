package com.yeoksamunni.common.session;

import com.yeoksamunni.auth.dto.EmailPurpose;
import com.yeoksamunni.auth.dto.VerifiedEmail;
import com.yeoksamunni.common.exception.ApiException;
import com.yeoksamunni.common.interceptor.LoginInterceptor;
import com.yeoksamunni.member.dto.MemberResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;

import java.time.Duration;

// 세션에 값을 넣고 빼는 곳. 권한이 바뀔 때마다 세션 ID를 새로 발급해서 세션 고정 공격을 막음
public final class LoginSession {

    private static final String VERIFIED_EMAIL = "verifiedEmail";
    private static final long VERIFIED_FOR = Duration.ofMinutes(30).toMillis();

    private LoginSession() {
    }

    public static void login(HttpServletRequest request, MemberResponse member) {
        HttpSession session = renew(request);
        session.removeAttribute(VERIFIED_EMAIL);
        session.setAttribute(LoginInterceptor.LOGIN_MEMBER, member);
    }

    public static void saveVerified(HttpServletRequest request, VerifiedEmail verified) {
        renew(request).setAttribute(VERIFIED_EMAIL, verified);
    }

    // 이 목적으로 인증을 마친 이메일. 없거나 30분이 지났으면 403
    public static String verifiedEmail(HttpServletRequest request, EmailPurpose purpose) {
        HttpSession session = request.getSession(false);
        if (session != null && session.getAttribute(VERIFIED_EMAIL) instanceof VerifiedEmail verified
                && verified.purpose() == purpose
                && System.currentTimeMillis() - verified.verifiedAt() < VERIFIED_FOR) {
            return verified.email();
        }
        throw new ApiException(HttpStatus.FORBIDDEN, "EMAIL_NOT_VERIFIED", "이메일 인증을 먼저 해주세요");
    }

    private static HttpSession renew(HttpServletRequest request) {
        request.getSession(true);
        request.changeSessionId();
        return request.getSession();
    }
}
