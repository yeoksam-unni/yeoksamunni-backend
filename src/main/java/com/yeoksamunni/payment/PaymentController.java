package com.yeoksamunni.payment;

import com.yeoksamunni.common.interceptor.LoginInterceptor;
import com.yeoksamunni.member.dto.MemberResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// 크레딧 충전 (토스 테스트 결제). 실제 돈은 오가지 않음
@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @GetMapping("/products")
    public List<PaymentProperties.Product> products() {
        return paymentService.products();
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse order(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember,
            @Valid @RequestBody OrderRequest request) {
        return paymentService.order(loginMember.getId(), loginMember.isGuest(), request.productCode());
    }

    @GetMapping("/orders/{orderId}")
    public PaymentResponse get(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember,
            @PathVariable String orderId) {
        return paymentService.get(loginMember.getId(), orderId);
    }

    // 로그인하지 않아도 됨 (WebConfig). 이유는 PaymentService.confirm
    @PostMapping("/confirm")
    public PaymentResponse confirm(@Valid @RequestBody ConfirmRequest request) {
        return paymentService.confirm(request);
    }
}
