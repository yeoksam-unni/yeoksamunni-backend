package com.yeoksamunni.auth.dto;

import java.io.Serializable;

// 인증을 마친 이메일. 세션에만 저장하고 가입·비밀번호 변경에 한 번 씀
public record VerifiedEmail(String email, EmailPurpose purpose, long verifiedAt) implements Serializable {
    private static final long serialVersionUID = 1L;
}
