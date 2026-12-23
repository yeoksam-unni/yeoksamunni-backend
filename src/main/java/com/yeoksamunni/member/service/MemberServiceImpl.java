package com.yeoksamunni.member.service;

import com.yeoksamunni.common.exception.DuplicateEmailException;
import com.yeoksamunni.common.exception.LoginFailException;
import com.yeoksamunni.member.dao.MemberDao;
import com.yeoksamunni.member.dto.LoginRequest;
import com.yeoksamunni.member.dto.Member;
import com.yeoksamunni.member.dto.MemberResponse;
import com.yeoksamunni.member.dto.SignupRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class MemberServiceImpl implements MemberService {

    private final MemberDao memberDao;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public MemberResponse signup(Long guestId, String verifiedEmail, SignupRequest request) {
        if (memberDao.countByEmail(verifiedEmail) > 0) {
            throw new DuplicateEmailException();
        }

        Member member = new Member();
        member.setEmail(verifiedEmail);
        member.setPassword(passwordEncoder.encode(request.getPassword())); // 평문 저장 X
        member.setNickname(request.getNickname());
        member.setGender(request.getGender());
        member.setPhone(request.getPhone().replaceAll("\\D", ""));
        try {
            member.setId(guestId);
            if (guestId == null || memberDao.convertGuest(member) == 0) {
                memberDao.insert(member);
            }
        } catch (DuplicateKeyException e) { // 같은 메일로 동시에 가입한 경우
            throw new DuplicateEmailException();
        }

        return MemberResponse.from(member);
    }

    @Override
    public MemberResponse login(LoginRequest request) {
        Member member = memberDao.selectByEmail(request.getEmail());

        // 이메일이 없는 경우와 비밀번호가 틀린 경우를 같은 메시지로 처리
        // 같이 이야기해보기
        if (member == null || !passwordEncoder.matches(request.getPassword(), member.getPassword())) {
            throw new LoginFailException();
        }
        return MemberResponse.from(member);
    }

    // 바꾸기 전에 로그인한 세션은 모두 끊김 (LoginInterceptor에서 확인)
    @Override
    public void resetPassword(String verifiedEmail, String newPassword) {
        memberDao.updatePassword(verifiedEmail, passwordEncoder.encode(newPassword),
                LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS));
    }
}
