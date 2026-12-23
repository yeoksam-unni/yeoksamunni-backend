package com.yeoksamunni.common.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

// 화면이 code를 보고 다르게 움직여야 하는 오류
@Getter
public class ApiException extends RuntimeException {
    private final HttpStatus status;
    private final String code;

    public ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }
}
