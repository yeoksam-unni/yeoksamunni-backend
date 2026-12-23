package com.yeoksamunni.member.service;

import com.yeoksamunni.member.dto.LoginRequest;
import com.yeoksamunni.member.dto.MemberResponse;
import com.yeoksamunni.member.dto.SignupRequest;

public interface MemberService {

    // guestId: 둘러보기 중에 가입하면 그 게스트의 id, 아니면 null
    MemberResponse signup(Long guestId, String verifiedEmail, SignupRequest request);

    MemberResponse login(LoginRequest request);

    // 본인 전화번호. 게스트는 쓸 수 없음
    String phone(Long memberId);

    String changePhone(Long memberId, String phone);

    // 회원과 기록을 모두 지우고 모든 기기에서 로그아웃. 되돌릴 수 없어서 비밀번호를 다시 확인
    void withdraw(Long memberId, String password);

    void resetPassword(String verifiedEmail, String newPassword);
}
