package com.yeoksamunni.credit;

import java.time.LocalDateTime;

// 원장 한 줄 (사용 내역 화면용). type: CHARGE / USE / REFUND / GRANT
public record CreditEntry(Long id, String type, int amount, String reason, LocalDateTime createdAt) {
}
