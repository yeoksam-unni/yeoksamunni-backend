package com.yeoksamunni.payment;

// 토스 Payment 객체에서 쓰는 값만. status: READY, IN_PROGRESS, DONE, CANCELED, PARTIAL_CANCELED, ABORTED, EXPIRED
public record TossPayment(String paymentKey, String orderId, String status, int totalAmount) {
}
