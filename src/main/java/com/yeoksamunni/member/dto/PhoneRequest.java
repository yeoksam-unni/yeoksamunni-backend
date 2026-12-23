package com.yeoksamunni.member.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

// 마이페이지에서 전화번호 바꾸기
public record PhoneRequest(
        @NotBlank(message = "전화번호를 입력해주세요")
        @Pattern(regexp = PHONE, message = PHONE_MESSAGE)
        String phone) {

    // 하이픈은 있어도 없어도 됨. 저장할 때는 숫자만 (가입할 때도 같은 규칙)
    static final String PHONE = "010[- ]?\\d{4}[- ]?\\d{4}";
    static final String PHONE_MESSAGE = "전화번호는 010으로 시작하는 11자리로 입력해주세요";
}
