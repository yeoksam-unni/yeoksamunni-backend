package com.yeoksamunni.common.interceptor;

import com.yeoksamunni.member.dao.MemberDao;
import com.yeoksamunni.member.dto.LoginState;
import com.yeoksamunni.member.dto.MemberResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.LocalDateTime;

// 로그인이 필요한 API 앞에서 세션 확인. 나중에 JWT로 바꾸면 이 자리가 JWT 필터가 됨
@RequiredArgsConstructor
public class LoginInterceptor implements HandlerInterceptor {

    public static final String LOGIN_MEMBER = "loginMember";
    public static final String LOGIN_AT = "loginAt";

    public static final String GUEST_ID = LoginInterceptor.class.getName() + ".guestId"; // 요청에 저장. 게스트일 때만

    private final MemberDao memberDao;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true; // CORS preflight 통과
        }

        HttpSession session = request.getSession(false);
        if (session == null || !stillValid(request, session)) {
            response.setStatus(HttpStatus.UNAUTHORIZED.value());
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":\"UNAUTHORIZED\",\"message\":\"로그인이 필요합니다\"}");
            return false;
        }
        return true;
    }

    // 세션은 14일까지 살아 있으니, 그사이 회원이 지워지거나 비밀번호가 바뀌었는지 DB에서 확인
    private boolean stillValid(HttpServletRequest request, HttpSession session) {
        if (!(session.getAttribute(LOGIN_MEMBER) instanceof MemberResponse member)
                || !(session.getAttribute(LOGIN_AT) instanceof LocalDateTime loginAt)) {
            return false;
        }
        LoginState state = memberDao.selectLoginState(member.getId());
        if (state == null || state.guestExpired()
                || (state.passwordChangedAt() != null && !loginAt.isAfter(state.passwordChangedAt()))) {
            return false;
        }
        if (state.guest()) {
            request.setAttribute(GUEST_ID, member.getId());
        }
        return true;
    }
}
