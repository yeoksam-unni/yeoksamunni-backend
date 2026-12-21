package com.yeoksamunni.common.exception;

// @Valid로 못 잡는 입력 오류 (없는 필터 코드, 중복 필터 등) → 400
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}
