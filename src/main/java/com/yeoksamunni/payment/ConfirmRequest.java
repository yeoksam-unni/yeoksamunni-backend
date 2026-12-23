package com.yeoksamunni.payment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// 토스가 successUrl에 붙여준 값 그대로
public record ConfirmRequest(
        @NotBlank(message = "결제 정보가 없어요") @Size(max = 200, message = "결제 정보를 확인해주세요") String paymentKey,
        @NotBlank(message = "주문 번호가 없어요") @Size(max = 64, message = "주문 번호를 확인해주세요") String orderId,
        @NotNull(message = "결제 금액이 없어요") Integer amount) {
}
