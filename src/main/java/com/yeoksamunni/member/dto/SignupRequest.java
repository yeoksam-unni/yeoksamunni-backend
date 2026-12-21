package com.yeoksamunni.member.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class SignupRequest {

    @NotBlank(message = "이메일을 입력해주세요")
    @Email(message = "이메일 형식이 아닙니다")
    private String email;

    @NotBlank(message = "비밀번호를 입력해주세요")
    @Size(min = 8, max = 30, message = "비밀번호는 8~30자로 입력해주세요")
    private String password;

    @NotBlank(message = "닉네임을 입력해주세요")
    @Size(max = 30, message = "닉네임은 30자 이하로 입력해주세요")
    private String nickname;

    // F 여자, M 남자 (화면에는 여자/남자로 표시)
    @NotBlank(message = "성별을 선택해주세요")
    @Pattern(regexp = "[FM]", message = "성별은 여자, 남자 중 하나여야 합니다")
    private String gender;
}
