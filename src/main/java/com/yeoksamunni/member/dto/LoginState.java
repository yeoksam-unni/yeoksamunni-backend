package com.yeoksamunni.member.dto;

import java.time.LocalDateTime;

// 세션이 아직 유효한지 확인할 때 쓰는 값
public record LoginState(LocalDateTime passwordChangedAt, boolean guest, boolean guestExpired) {
}
