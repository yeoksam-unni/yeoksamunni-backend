package com.yeoksamunni.payment;

// status: READY(결제 전) / CONFIRMING(확인 중) / DONE(충전됨) / FAILED. 로그인 없이도 받으므로 회원 정보를 넣지 말 것
public record PaymentResponse(String orderId, String status, int amount, int credits, String message) {

    static PaymentResponse from(PaymentOrder order) {
        return new PaymentResponse(order.getOrderId(), order.getStatus(), order.getAmount(), order.getCredits(),
                order.getFailMessage());
    }
}
