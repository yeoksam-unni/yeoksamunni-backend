package com.yeoksamunni.member.service;

import com.yeoksamunni.common.exception.ApiException;
import com.yeoksamunni.common.exception.DuplicateEmailException;
import com.yeoksamunni.common.exception.LoginFailException;
import com.yeoksamunni.credit.CreditService;
import com.yeoksamunni.member.dao.MemberDao;
import com.yeoksamunni.member.dto.LoginRequest;
import com.yeoksamunni.member.dto.Member;
import com.yeoksamunni.member.dto.MemberResponse;
import com.yeoksamunni.member.dto.SignupRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class MemberServiceImpl implements MemberService {

    private final MemberDao memberDao;
    private final PasswordEncoder passwordEncoder;
    private final CreditService creditService;
    private final PasswordLimiter passwordLimiter;

    // 없는 이메일일 때 대신 비교할 값 (아무 비밀번호와도 맞지 않음). 비교를 건너뛰면 답이 빨라서 가입 여부가 드러남
    static final String NO_MEMBER = "$2y$10$jW9s1Qs4QwQ0RLuJKviveOG7DMFHh0iLNon6OqKSi0fGCvVWB2vYe";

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
        member.setPhone(digits(request.getPhone()));
        try {
            member.setId(guestId);
            if (guestId == null || memberDao.convertGuest(member) == 0) {
                memberDao.insert(member);
            }
        } catch (DuplicateKeyException e) { // 같은 메일로 동시에 가입한 경우
            throw new DuplicateEmailException();
        }
        creditService.grantSignup(member.getId());

        return MemberResponse.from(member);
    }

    @Override
    public MemberResponse login(LoginRequest request, String ip) {
        Member member = memberDao.selectByEmail(request.getEmail());

        // 이메일이 없는 경우와 비밀번호가 틀린 경우를 같은 메시지로 처리
        // 같이 이야기해보기
        String account = member == null ? "none:" + request.getEmail().toLowerCase(Locale.ROOT) : account(member.getId());
        passwordLimiter.take(account, ip);
        boolean matches = passwordEncoder.matches(request.getPassword(), member == null ? NO_MEMBER : member.getPassword());
        if (member == null || !matches) {
            throw new LoginFailException();
        }
        passwordLimiter.succeed(account, ip);
        return MemberResponse.from(member);
    }

    @Override
    public String phone(Long memberId) {
        Member member = memberDao.selectById(memberId);
        if (member == null || member.isGuest()) {
            throw memberOnly("전화번호는 가입할 때 입력할 수 있어요");
        }
        return member.getPhone();
    }

    @Override
    public String changePhone(Long memberId, String phone) {
        String digits = digits(phone);
        // 같은 번호로 저장해도 1 (MySQL 드라이버는 바뀐 줄이 아니라 찾은 줄을 셈)
        if (memberDao.updatePhone(memberId, digits) == 0) {
            throw memberOnly("전화번호는 가입할 때 입력할 수 있어요");
        }
        return digits;
    }

    @Override
    @Transactional
    public void withdraw(Long memberId, String password, String ip) {
        Member member = memberDao.selectById(memberId);
        if (member == null || member.isGuest()) {
            throw memberOnly("둘러보기 기록은 로그아웃하면 사라져요");
        }
        passwordLimiter.take(account(memberId), ip); // 로그인과 같이 셈
        if (!passwordEncoder.matches(password, member.getPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "WRONG_PASSWORD", "비밀번호가 맞지 않아요");
        }
        passwordLimiter.succeed(account(memberId), ip);
        memberDao.delete(memberId);
        memberDao.deleteEmailCodes(member.getEmail());
        memberDao.deleteSessions(String.valueOf(memberId));
    }

    // 이메일은 대소문자를 바꿔 적어도 같은 회원이라 회원 번호로 셈
    private static String account(Long memberId) {
        return "member:" + memberId;
    }

    private static String digits(String phone) {
        return phone.replaceAll("\\D", "");
    }

    private static ApiException memberOnly(String message) {
        return new ApiException(HttpStatus.FORBIDDEN, "MEMBER_ONLY", message);
    }

    // 바꾸기 전에 로그인한 세션은 모두 끊김 (LoginInterceptor에서 확인)
    @Override
    public void resetPassword(String verifiedEmail, String newPassword) {
        memberDao.updatePassword(verifiedEmail, passwordEncoder.encode(newPassword),
                LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS));
        Member member = memberDao.selectByEmail(verifiedEmail);
        if (member != null) {
            passwordLimiter.clear(account(member.getId()));
        }
    }
}
