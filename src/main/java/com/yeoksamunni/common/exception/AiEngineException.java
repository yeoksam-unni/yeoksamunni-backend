package com.yeoksamunni.common.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

// AI 서버 호출 실패. 원인에 따라 상태 코드가 다름 (얼굴 없음 422, 서버 꺼짐 503 등)
@Getter
public class AiEngineException extends RuntimeException {
    private final HttpStatus status;

    public AiEngineException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }
}
