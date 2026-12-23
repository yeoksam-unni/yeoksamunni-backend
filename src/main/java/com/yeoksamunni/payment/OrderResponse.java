package com.yeoksamunni.payment;

// 결제창을 여는 데 필요한 값. customerKey는 카드를 저장하지 않아서 주문마다 새로 만듦
public record OrderResponse(String orderId, int amount, String orderName, String clientKey, String customerKey) {
}
