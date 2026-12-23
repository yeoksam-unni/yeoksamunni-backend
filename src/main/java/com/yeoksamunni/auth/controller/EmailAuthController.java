package com.yeoksamunni.auth.controller;

import com.yeoksamunni.auth.dto.EmailSendRequest;
import com.yeoksamunni.auth.dto.EmailVerifyRequest;
import com.yeoksamunni.auth.service.EmailAuthService;
import com.yeoksamunni.common.session.LoginSession;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth/email")
@RequiredArgsConstructor
public class EmailAuthController {

    private final EmailAuthService emailAuthService;

    // 인증번호 보내기. 가입된 메일인지는 응답으로 알 수 없음
    @PostMapping("/send")
    public ResponseEntity<Void> send(@Valid @RequestBody EmailSendRequest request) {
        emailAuthService.send(request.email(), request.purpose());
        return ResponseEntity.noContent().build();
    }

    // 인증번호 확인 → 세션에 인증된 이메일 저장
    @PostMapping("/verify")
    public ResponseEntity<Void> verify(@Valid @RequestBody EmailVerifyRequest request,
                                       HttpServletRequest httpRequest) {
        LoginSession.saveVerified(httpRequest,
                emailAuthService.verify(request.email(), request.purpose(), request.code()));
        return ResponseEntity.noContent().build();
    }
}
