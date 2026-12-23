package com.yeoksamunni.report.send;

import com.yeoksamunni.common.interceptor.LoginInterceptor;
import com.yeoksamunni.member.dto.MemberResponse;
import com.yeoksamunni.report.dto.ReportDetailResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class ReportSendController {

    private final ReportSendService sendService;

    // 이메일로 받기. 회원은 가입한 이메일로, 게스트는 입력한 이메일로
    @PostMapping("/api/reports/{reportId}/email")
    public ReportSendResponse send(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember,
            @PathVariable Long reportId,
            @RequestHeader(value = "Idempotency-Key", required = false) String requestKey,
            @Valid @RequestBody ReportSendRequest request) {
        return sendService.send(loginMember.getId(), reportId, requestKey, request.email());
    }

    // 메일로 받은 링크. 로그인하지 않아도 됨 (WebConfig). 토큰이 주소에 남지 않게 헤더로 받음
    @GetMapping("/api/shared-reports")
    public ResponseEntity<ReportDetailResponse> open(
            @RequestHeader(value = "X-Report-Token", required = false) String token) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(sendService.open(token));
    }
}
