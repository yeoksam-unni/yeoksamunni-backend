package com.yeoksamunni.usage;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Map;

@ConfigurationProperties("yeoksam.daily")
public record DailyLimitProperties(Map<DailyFeature, Integer> limits) {
}
