package com.yeoksamunni.member.controller;

import com.yeoksamunni.common.interceptor.LoginInterceptor;
import com.yeoksamunni.member.dto.LoginRequest;
import com.yeoksamunni.member.dto.MemberResponse;
import com.yeoksamunni.member.dto.SignupRequest;
import com.yeoksamunni.member.service.MemberService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;

    // 회원가입
    @PostMapping("/signup")
    public ResponseEntity<MemberResponse> signup(@Valid @RequestBody SignupRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(memberService.signup(request));
    }

    // 로그인 → 세션에 회원 정보 저장 (JSESSIONID 쿠키 발급)
    @PostMapping("/login")
    public ResponseEntity<MemberResponse> login(@Valid @RequestBody LoginRequest request,
                                                HttpServletRequest httpRequest) {
        MemberResponse member = memberService.login(request);

        HttpSession oldSession = httpRequest.getSession(false);
        if (oldSession != null) {
            oldSession.invalidate(); // 세션 고정 공격 방지: 로그인할 때 새 세션 발급
        }
        HttpSession session = httpRequest.getSession(true);
        session.setAttribute(LoginInterceptor.LOGIN_MEMBER, member);

        return ResponseEntity.ok(member);
    }

    // 로그아웃
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest httpRequest) {
        HttpSession session = httpRequest.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return ResponseEntity.noContent().build();
    }

    // 내 정보 (로그인 필요 - LoginInterceptor에서 확인)
    @GetMapping("/me")
    public ResponseEntity<MemberResponse> me(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember) {
        return ResponseEntity.ok(loginMember);
    }
}
