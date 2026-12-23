package com.yeoksamunni.auth.dto;

// 보낸 시각은 넣지 않음: 걸린 시간으로 가입 여부를 짐작할 수 있음
public record EmailStatusResponse(SendStatus status) {
}
