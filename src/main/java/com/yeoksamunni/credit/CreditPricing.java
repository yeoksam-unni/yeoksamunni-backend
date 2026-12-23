package com.yeoksamunni.credit;

import com.yeoksamunni.gmskey.CurrentGmsKey;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

// 이번 호출에 크레딧을 얼마나 받을지 정하는 유일한 곳
// 내 GMS 키로 부르는 요청은 0. 원장에는 USE 0, 이유 own-key로 남음
@Component
@RequiredArgsConstructor
public class CreditPricing {

    private final CreditProperties properties;

    // reason: 원장에 남길 이유
    public record Price(int cost, String reason) {
    }

    public Price priceOf(CreditFeature feature) {
        if (CurrentGmsKey.get() != null) {
            return new Price(0, "own-key");
        }
        return new Price(properties.costs().get(feature), feature.reason());
    }
}
