package com.yeoksamunni.auth.controller;

import com.yeoksamunni.auth.dto.EmailPurpose;
import com.yeoksamunni.auth.dto.VerifiedEmail;
import com.yeoksamunni.auth.service.EmailAuthService;
import com.yeoksamunni.common.session.LoginSession;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

// k6 부하테스트용: 메일 없이 인증된 것으로 처리 (가입 전용)
// local 프로필에서만 생김. 시작 스크립트와 배포에서 켜지지 않는지는 LocalProfileUnitTest가 확인
@Profile("local")
@RestController
public class LocalEmailAuthController {

    public record Request(String email) {
    }

    @PostMapping("/api/auth/email/test-verify")
    public ResponseEntity<Void> verify(@RequestBody Request request, HttpServletRequest httpRequest) {
        LoginSession.saveVerified(httpRequest, new VerifiedEmail(
                EmailAuthService.normalize(request.email()), EmailPurpose.SIGNUP, System.currentTimeMillis()));
        return ResponseEntity.noContent().build();
    }
}
