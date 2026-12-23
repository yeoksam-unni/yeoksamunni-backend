package com.yeoksamunni.credit;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Map;

// signup, guest: 처음 한 번 주는 크레딧
@ConfigurationProperties("yeoksam.credit")
public record CreditProperties(int signup, int guest, Map<CreditFeature, Integer> costs) {
}
