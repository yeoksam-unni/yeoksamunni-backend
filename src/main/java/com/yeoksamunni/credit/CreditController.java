package com.yeoksamunni.credit;

import com.yeoksamunni.common.interceptor.LoginInterceptor;
import com.yeoksamunni.member.dto.MemberResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// 내 크레딧 (로그인 필요)
@RestController
@RequestMapping("/api/credits")
@RequiredArgsConstructor
public class CreditController {

    private final CreditService creditService;

    // 잔액과 기능별 비용
    @GetMapping
    public CreditResponse credit(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember) {
        return creditService.get(loginMember.getId());
    }

    // 사용 내역 (최신순 20개씩). 더 보려면 마지막 id를 before로
    @GetMapping("/ledger")
    public List<CreditEntry> ledger(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember,
            @RequestParam(required = false) Long before) {
        return creditService.ledger(loginMember.getId(), before);
    }
}
