package com.yeoksamunni.member.dto;

import java.time.LocalDateTime;

// 세션이 아직 유효한지 확인할 때 쓰는 값
// id를 같이 읽는 이유: 읽은 값이 모두 NULL이면 MyBatis가 행이 없는 것처럼 null을 줌
public record LoginState(Long id, LocalDateTime passwordChangedAt) {
}
