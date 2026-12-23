package com.yeoksamunni.report.send;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// email은 게스트만 보냄. 회원은 가입한 이메일로만 보내므로 무시함
public record ReportSendRequest(
        @Email(message = "이메일 형식이 아닙니다")
        @Pattern(regexp = "[\\x21-\\x7E]*", message = "이메일 형식이 아닙니다")
        @Size(max = 100, message = "이메일은 100자 이하로 입력해주세요")
        String email) {

    // 요청을 로그에 찍어도 주소가 남지 않게
    @Override
    public String toString() {
        return "ReportSendRequest[email=***]";
    }
}
