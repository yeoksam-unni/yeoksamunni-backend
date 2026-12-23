package com.yeoksamunni.credit;

// 크레딧이 드는 AI 기능. 비용은 application.yml의 yeoksam.credit.costs
public enum CreditFeature {
    REPORT, CHAT, PURSUIT;

    // 원장의 reason
    public String reason() {
        return name().toLowerCase();
    }
}
