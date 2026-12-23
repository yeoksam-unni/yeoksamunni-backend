package com.yeoksamunni.payment;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// payment_order 테이블 한 줄. 금액과 크레딧은 주문할 때 서버가 정한 값
@Getter
@Setter
@NoArgsConstructor
public class PaymentOrder {
    private Long id;
    private String orderId;
    private Long memberId;
    private String productCode;
    private int amount;
    private int credits;
    private String status;          // READY → CONFIRMING → DONE / FAILED
    private String paymentKey;
    private String failMessage;     // 화면에 보여줄 실패 이유
    private boolean expired;        // 승인을 시작하고 40분이 지남 (조회할 때 계산)
}
