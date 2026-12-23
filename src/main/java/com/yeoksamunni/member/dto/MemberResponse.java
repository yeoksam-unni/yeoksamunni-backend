package com.yeoksamunni.member.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

// 세션(DB)에 직렬화해서 저장하고 응답으로도 내려주는 값 (비밀번호 없음)
@Getter
@AllArgsConstructor
public class MemberResponse implements java.io.Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private String email;
    private String nickname;
    private String gender;      // F 여자, M 남자 (닮은 연예인을 같은 성별에서 찾을 때 씀)
    private boolean guest;      // 둘러보기 중

    public static MemberResponse from(Member member) {
        return new MemberResponse(member.getId(), member.getEmail(), member.getNickname(), member.getGender(), member.isGuest());
    }
}
