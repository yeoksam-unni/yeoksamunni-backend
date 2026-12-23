package com.yeoksamunni.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// 영문 주소만 받음: DB는 é와 e를 같은 글자로 보기 때문에, 비슷한 글자로 남의 계정 코드를 받을 수 있음
public record EmailSendRequest(
        @NotBlank(message = "이메일을 입력해주세요")
        @Email(message = "이메일 형식이 아닙니다")
        @Pattern(regexp = "[\\x21-\\x7E]*", message = "이메일 형식이 아닙니다")
        @Size(max = 100, message = "이메일은 100자 이하로 입력해주세요")
        String email,

        @NotNull(message = "인증 목적이 필요합니다")
        EmailPurpose purpose) {
}
