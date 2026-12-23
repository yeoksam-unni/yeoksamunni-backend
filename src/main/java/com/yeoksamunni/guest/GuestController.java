package com.yeoksamunni.guest;

import com.yeoksamunni.common.session.LoginSession;
import com.yeoksamunni.member.dto.MemberResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class GuestController {

    private final GuestService guestService;

    // 둘러보기: 게스트 회원을 만들고 바로 로그인
    // getRemoteAddr()는 믿는 프록시(배포의 caddy)를 거친 요청이면 Tomcat이 X-Forwarded-For의 실제 주소로 바꿔줌.
    // 헤더를 직접 읽으면 위조할 수 있으니 읽지 말 것
    @PostMapping("/api/members/guest")
    public ResponseEntity<MemberResponse> start(HttpServletRequest request) {
        MemberResponse guest = guestService.create(request.getRemoteAddr());
        LoginSession.login(request, guest);
        return ResponseEntity.status(HttpStatus.CREATED).body(guest);
    }
}
