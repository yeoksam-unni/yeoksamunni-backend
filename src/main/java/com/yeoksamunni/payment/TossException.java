package com.yeoksamunni.payment;

import lombok.Getter;

// 토스 호출 실패. rejected가 false면 승인됐는지 알 수 없는 상태 (타임아웃, 토스 오류) → 조회로 확인해야 함
@Getter
public class TossException extends RuntimeException {
    private final String code;
    private final boolean rejected;

    TossException(String code, String message, boolean rejected) {
        super(message);
        this.code = code;
        this.rejected = rejected;
    }
}
