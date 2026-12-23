package com.yeoksamunni.member.service;

import com.yeoksamunni.member.dto.LoginRequest;
import com.yeoksamunni.member.dto.MemberResponse;
import com.yeoksamunni.member.dto.SignupRequest;

public interface MemberService {

    MemberResponse signup(String verifiedEmail, SignupRequest request);

    MemberResponse login(LoginRequest request);

    void resetPassword(String verifiedEmail, String newPassword);
}
