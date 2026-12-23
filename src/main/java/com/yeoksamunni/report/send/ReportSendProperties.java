package com.yeoksamunni.report.send;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("yeoksam.report-send")
public record ReportSendProperties(int cooldownSeconds, int dailyPerMember, int dailyPerGuest) {
}
