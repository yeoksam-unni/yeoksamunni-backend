package com.yeoksamunni.payment;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface PaymentDao {

    int insert(PaymentOrder order);

    PaymentOrder select(String orderId);

    // READY일 때만. 동시에 와도 1건만 1을 받음
    int startConfirm(@Param("orderId") String orderId, @Param("paymentKey") String paymentKey);

    // CONFIRMING일 때만. 0이면 다른 쪽이 먼저 끝낸 것
    int complete(String orderId);

    int fail(@Param("orderId") String orderId, @Param("code") String code, @Param("message") String message);

    // 승인을 시작하고 1분이 지났는데 결과를 모르는 주문
    List<PaymentOrder> selectUnknown();

    int deleteOldReady();
}
