package com.yeoksamunni.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record EmailVerifyRequest(
        @NotBlank(message = "이메일을 입력해주세요")
        String email,

        @NotNull(message = "인증 목적이 필요합니다")
        EmailPurpose purpose,

        @NotNull(message = "인증번호를 입력해주세요")
        @Pattern(regexp = "[0-9]{6}", message = "인증번호 6자리를 입력해주세요")
        String code) {
}
