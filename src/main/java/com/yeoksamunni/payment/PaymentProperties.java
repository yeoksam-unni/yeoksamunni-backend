package com.yeoksamunni.payment;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties("yeoksam.payment")
public record PaymentProperties(List<Product> products) {

    // amount: 원, credits: 충전되는 크레딧
    public record Product(String code, String name, int amount, int credits) {
    }
}
