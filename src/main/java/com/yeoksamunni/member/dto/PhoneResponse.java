package com.yeoksamunni.member.dto;

// 본인에게만 보여주는 전화번호 (숫자만). 세션과 다른 회원 응답에는 넣지 않음
public record PhoneResponse(String phone) {
}
