package com.yeoksamunni.guest;

import com.yeoksamunni.common.exception.ApiException;
import com.yeoksamunni.common.interceptor.LoginInterceptor;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.util.Set;

// 게스트에게만 적용: AI 기능은 정해진 횟수까지, 수다방은 읽기만 (발표 질문함은 쓸 수 있음). LoginInterceptor 다음에 실행됨
@RequiredArgsConstructor
public class GuestInterceptor implements HandlerInterceptor {

    private static final String TAKEN = GuestInterceptor.class.getName() + ".taken";

    // 글이 질문함 것인지는 본문이나 DB를 봐야 알 수 있어서 PostService가 확인함. 댓글은 여기서 막음
    private static final Set<String> POST_WRITES = Set.of("POST /api/posts", "PUT /api/posts/{id}", "DELETE /api/posts/{id}");

    private final GuestDao guestDao;
    private final GuestProperties properties;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(request.getAttribute(LoginInterceptor.GUEST_ID) instanceof Long guestId)) {
            return true;
        }
        Object path = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if (String.valueOf(path).startsWith("/api/posts") && !"GET".equals(request.getMethod())
                && !POST_WRITES.contains(request.getMethod() + " " + path)) {
            throw memberOnlyPost();
        }

        GuestFeature feature = GuestFeature.of(request.getMethod(), path);
        if (feature != null) {
            int limit = properties.limits().get(feature);
            guestDao.createUsage(guestId, feature);
            if (guestDao.takeUsage(guestId, feature, limit) == 0) {
                throw new ApiException(HttpStatus.FORBIDDEN, "GUEST_LIMIT",
                        feature.getLabel() + " 기능은 게스트로 " + limit + "번까지 쓸 수 있어요. 가입하면 계속 쓸 수 있어요");
            }
            request.setAttribute(TAKEN, feature);
        }
        return true;
    }

    public static ApiException memberOnlyPost() {
        return new ApiException(HttpStatus.FORBIDDEN, "MEMBER_ONLY", "수다방 글과 댓글은 가입하면 쓸 수 있어요");
    }

    // 실패한 요청은 횟수를 돌려줌
    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        if (request.getAttribute(TAKEN) instanceof GuestFeature feature && (ex != null || response.getStatus() >= 400)) {
            guestDao.refundUsage((Long) request.getAttribute(LoginInterceptor.GUEST_ID), feature);
        }
    }
}
