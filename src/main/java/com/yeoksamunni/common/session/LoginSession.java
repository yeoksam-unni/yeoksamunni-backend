package com.yeoksamunni.common.session;

import com.yeoksamunni.auth.dto.EmailPurpose;
import com.yeoksamunni.auth.dto.VerifiedEmail;
import com.yeoksamunni.common.exception.ApiException;
import com.yeoksamunni.common.interceptor.LoginInterceptor;
import com.yeoksamunni.member.dto.MemberResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.session.FindByIndexNameSessionRepository;

import java.time.Duration;
import java.time.LocalDateTime;

// 세션에 값을 넣고 빼는 곳. 권한이 바뀔 때마다 세션 ID를 새로 발급해서 세션 고정 공격을 막음
public final class LoginSession {

    private static final String VERIFIED_EMAIL = "verifiedEmail";
    private static final String EMAIL_REQUEST = "emailRequest"; // 마지막으로 인증번호를 요청한 ID
    // SPRING_SESSION.PRINCIPAL_NAME에 회원 id를 남김. 탈퇴할 때 모든 기기의 세션을 찾아 지우려고
    private static final String PRINCIPAL = FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME;
    private static final long VERIFIED_FOR = Duration.ofMinutes(30).toMillis();

    private LoginSession() {
    }

    public static void login(HttpServletRequest request, MemberResponse member) {
        HttpSession session = renew(request);
        session.removeAttribute(VERIFIED_EMAIL);
        session.removeAttribute(EMAIL_REQUEST);
        session.setAttribute(LoginInterceptor.LOGIN_MEMBER, member);
        session.setAttribute(LoginInterceptor.LOGIN_AT, LocalDateTime.now());
        session.setAttribute(PRINCIPAL, String.valueOf(member.getId()));
    }

    // 둘러보기 중인 게스트의 id. 게스트가 아니면 null
    public static Long guestId(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session != null && session.getAttribute(LoginInterceptor.LOGIN_MEMBER) instanceof MemberResponse member
                && member.isGuest() ? member.getId() : null;
    }

    // 로그인과 인증 기록을 모두 지움 (비밀번호를 바꾼 뒤)
    public static void clear(HttpServletRequest request) {
        HttpSession session = renew(request);
        session.removeAttribute(VERIFIED_EMAIL);
        session.removeAttribute(EMAIL_REQUEST);
        session.removeAttribute(LoginInterceptor.LOGIN_MEMBER);
        session.removeAttribute(LoginInterceptor.LOGIN_AT);
        session.removeAttribute(PRINCIPAL);
    }

    public static void saveEmailRequest(HttpServletRequest request, Long requestId) {
        request.getSession(true).setAttribute(EMAIL_REQUEST, requestId);
    }

    // 이 세션에서 보낸 적이 없으면 null
    public static Long emailRequest(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session == null ? null : (Long) session.getAttribute(EMAIL_REQUEST);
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
