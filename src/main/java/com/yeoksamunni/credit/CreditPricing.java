package com.yeoksamunni.credit;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

// 이번 호출에 크레딧을 얼마나 받을지 정하는 유일한 곳
// 10번(내 GMS 키): 세션에 키가 있으면 new Price(0, "own-key")를 돌려주면 됨. 차감과 환불은 그대로 동작함
@Component
@RequiredArgsConstructor
public class CreditPricing {

    private final CreditProperties properties;

    // reason: 원장에 남길 이유
    public record Price(int cost, String reason) {
    }

    public Price priceOf(CreditFeature feature) {
        return new Price(properties.costs().get(feature), feature.reason());
    }
}
