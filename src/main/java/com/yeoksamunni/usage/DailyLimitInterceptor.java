package com.yeoksamunni.usage;

import com.yeoksamunni.common.exception.ApiException;
import com.yeoksamunni.common.interceptor.LoginInterceptor;
import com.yeoksamunni.member.dto.MemberResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

// 한 사람이 AI를 하루 종일 부르지 못하게 함. 회원과 게스트 모두 셈 (게스트는 GuestInterceptor의 더 작은 한도도 받음)
@RequiredArgsConstructor
public class DailyLimitInterceptor implements HandlerInterceptor {

    private static final String TAKEN = DailyLimitInterceptor.class.getName() + ".taken";

    private record Taken(Long memberId, DailyFeature feature) {
    }

    private final DailyUsageDao dailyUsageDao;
    private final DailyLimitProperties properties;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        DailyFeature feature = DailyFeature.of(request.getMethod(),
                request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE));
        if (feature == null) {
            return true;
        }
        // LoginInterceptor를 지났으므로 세션과 회원이 있음
        Long memberId = ((MemberResponse) request.getSession(false).getAttribute(LoginInterceptor.LOGIN_MEMBER)).getId();
        int limit = properties.limits().get(feature);
        dailyUsageDao.createRow(memberId, feature);
        if (dailyUsageDao.take(memberId, feature, limit) == 0) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "AI_DAILY_LIMIT",
                    feature.getLabel() + " 기능은 하루에 " + limit + "번까지 쓸 수 있어요. 내일 다시 이용해주세요");
        }
        request.setAttribute(TAKEN, new Taken(memberId, feature));
        return true;
    }

    // 서버 문제로 실패했을 때만 돌려줌. 얼굴이 없는 사진(422)처럼 AI가 일을 한 요청은 횟수에 들어감
    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        if (request.getAttribute(TAKEN) instanceof Taken taken && (ex != null || response.getStatus() >= 500)) {
            dailyUsageDao.refund(taken.memberId(), taken.feature());
        }
    }
}
