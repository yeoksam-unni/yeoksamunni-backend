package com.yeoksamunni.common.exception;

// 없는 리소스 → 404 (남의 리포트도 "없는 것"으로 처리해서 존재 여부를 숨김)
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
    }
}
