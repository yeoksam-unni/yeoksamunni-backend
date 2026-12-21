package com.yeoksamunni.member.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

// 세션에 저장하고 응답으로도 내려주는 값 (비밀번호 없음)
@Getter
@AllArgsConstructor
public class MemberResponse implements java.io.Serializable {
    private Long id;
    private String email;
    private String nickname;

    public static MemberResponse from(Member member) {
        return new MemberResponse(member.getId(), member.getEmail(), member.getNickname());
    }
}
