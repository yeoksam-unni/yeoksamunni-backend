package com.yeoksamunni.member.controller;

import com.yeoksamunni.auth.dto.EmailPurpose;
import com.yeoksamunni.common.interceptor.LoginInterceptor;
import com.yeoksamunni.common.session.LoginSession;
import com.yeoksamunni.gmskey.GmsKeyStore;
import com.yeoksamunni.member.dto.LoginRequest;
import com.yeoksamunni.member.dto.MemberResponse;
import com.yeoksamunni.member.dto.PasswordResetRequest;
import com.yeoksamunni.member.dto.PhoneRequest;
import com.yeoksamunni.member.dto.PhoneResponse;
import com.yeoksamunni.member.dto.SignupRequest;
import com.yeoksamunni.member.dto.WithdrawRequest;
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
    private final GmsKeyStore gmsKeyStore;     // 로그인이 바뀌면 넣어 둔 키를 지움

    // 회원가입 → 바로 로그인된 상태가 됨. 이메일은 요청이 아니라 세션의 인증된 이메일을 씀
    @PostMapping("/signup")
    public ResponseEntity<MemberResponse> signup(@Valid @RequestBody SignupRequest request,
                                                 HttpServletRequest httpRequest) {
        String email = LoginSession.verifiedEmail(httpRequest, EmailPurpose.SIGNUP);
        MemberResponse member = memberService.signup(LoginSession.guestId(httpRequest), email, request);
        gmsKeyStore.remove(httpRequest.getSession(false));
        LoginSession.login(httpRequest, member);
        return ResponseEntity.status(HttpStatus.CREATED).body(member);
    }

    // 로그인 → 세션에 회원 정보 저장 (JSESSIONID 쿠키 발급)
    @PostMapping("/login")
    public ResponseEntity<MemberResponse> login(@Valid @RequestBody LoginRequest request,
                                                HttpServletRequest httpRequest) {
        MemberResponse member = memberService.login(request, httpRequest.getRemoteAddr());
        gmsKeyStore.remove(httpRequest.getSession(false));
        LoginSession.login(httpRequest, member);
        return ResponseEntity.ok(member);
    }

    // 비밀번호 재설정. 이메일 인증(PASSWORD_RESET)을 마친 세션만. 끝나면 새 비밀번호로 로그인
    @PostMapping("/password/reset")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody PasswordResetRequest request,
                                              HttpServletRequest httpRequest) {
        String email = LoginSession.verifiedEmail(httpRequest, EmailPurpose.PASSWORD_RESET);
        memberService.resetPassword(email, request.password());
        gmsKeyStore.remove(httpRequest.getSession(false));
        LoginSession.clear(httpRequest);
        return ResponseEntity.noContent().build();
    }

    // 로그아웃
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest httpRequest) {
        HttpSession session = httpRequest.getSession(false);
        if (session != null) {
            gmsKeyStore.remove(session);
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

    // 내 전화번호 보기·바꾸기 (마이페이지)
    @GetMapping("/me/phone")
    public PhoneResponse phone(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember) {
        return new PhoneResponse(memberService.phone(loginMember.getId()));
    }

    @PutMapping("/me/phone")
    public PhoneResponse changePhone(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember,
            @Valid @RequestBody PhoneRequest request) {
        return new PhoneResponse(memberService.changePhone(loginMember.getId(), request.phone()));
    }

    // 회원 탈퇴
    @PostMapping("/me/withdraw")
    public ResponseEntity<Void> withdraw(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember,
            @Valid @RequestBody WithdrawRequest request, HttpServletRequest httpRequest, HttpSession session) {
        memberService.withdraw(loginMember.getId(), request.password(), httpRequest.getRemoteAddr());
        gmsKeyStore.removeMember(loginMember.getId());
        session.invalidate();
        return ResponseEntity.noContent().build();
    }
}
