package com.yeoksamunni.common.config;

import com.yeoksamunni.common.interceptor.LoginInterceptor;
import com.yeoksamunni.credit.CreditProperties;
import com.yeoksamunni.gmskey.GmsKeyInterceptor;
import com.yeoksamunni.gmskey.GmsKeyStore;
import com.yeoksamunni.guest.GuestDao;
import com.yeoksamunni.guest.GuestInterceptor;
import com.yeoksamunni.guest.GuestProperties;
import com.yeoksamunni.member.dao.MemberDao;
import com.yeoksamunni.payment.PaymentProperties;
import com.yeoksamunni.report.send.ReportSendProperties;
import com.yeoksamunni.usage.DailyLimitInterceptor;
import com.yeoksamunni.usage.DailyLimitProperties;
import com.yeoksamunni.usage.DailyUsageDao;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@EnableConfigurationProperties({GuestProperties.class, CreditProperties.class, PaymentProperties.class,
        ReportSendProperties.class, DailyLimitProperties.class})
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {

    // 로그인하지 않아도 되는 API
    private static final String[] PUBLIC = {
            "/api/health",
            "/api/auth/**",             // 이메일 인증 코드
            "/api/members/signup",
            "/api/members/login",
            "/api/members/guest",
            "/api/members/password/reset",
            "/api/members/logout",
            "/api/catalog/**",          // 매핑표 조회는 비로그인도 가능
            "/api/payments/confirm",    // 결제창에서 돌아온 곳에 로그인이 없을 수 있음 (PaymentService.confirm)
            "/api/shared-reports",      // 메일로 받은 링크. 24시간 토큰으로 확인 (ReportSendService.open)
            "/api/recommendations"      // 저장 없는 추천 미리보기
    };

    private final MemberDao memberDao;
    private final GuestDao guestDao;
    private final GuestProperties guestProperties;
    private final DailyUsageDao dailyUsageDao;
    private final DailyLimitProperties dailyLimitProperties;
    private final GmsKeyStore gmsKeyStore;

    @Value("${yeoksam.cors.allowed-origins}")
    private String[] allowedOrigins;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins(allowedOrigins)
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE")
                .allowCredentials(true); // 세션 쿠키 주고받기
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new LoginInterceptor(memberDao))
                .addPathPatterns("/api/**").excludePathPatterns(PUBLIC);
        registry.addInterceptor(new GuestInterceptor(guestDao, guestProperties))
                .addPathPatterns("/api/**").excludePathPatterns(PUBLIC);
        registry.addInterceptor(new DailyLimitInterceptor(dailyUsageDao, dailyLimitProperties))
                .addPathPatterns("/api/**").excludePathPatterns(PUBLIC);
        registry.addInterceptor(new GmsKeyInterceptor(gmsKeyStore))
                .addPathPatterns("/api/**").excludePathPatterns(PUBLIC);
    }
}
