package com.yeoksamunni.guest;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Map;

@ConfigurationProperties("yeoksam.guest")
public record GuestProperties(int perIpPerHour, Map<GuestFeature, Integer> limits) {
}
