package com.yeoksamunni.member.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PasswordResetRequest(
        @NotBlank(message = "비밀번호를 입력해주세요")
        @Size(min = 8, max = 30, message = "비밀번호는 8~30자로 입력해주세요")
        String password) {
}
