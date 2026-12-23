package com.yeoksamunni.member;

import com.yeoksamunni.common.exception.DuplicateEmailException;
import com.yeoksamunni.common.exception.LoginFailException;
import com.yeoksamunni.credit.CreditService;
import com.yeoksamunni.member.dao.MemberDao;
import com.yeoksamunni.member.dto.LoginRequest;
import com.yeoksamunni.member.dto.Member;
import com.yeoksamunni.member.dto.MemberResponse;
import com.yeoksamunni.member.dto.SignupRequest;
import com.yeoksamunni.member.service.MemberServiceImpl;
import com.yeoksamunni.member.service.PasswordLimiter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.*;

class MemberServiceImplTest {

    MemberDao memberDao;
    PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    MemberServiceImpl memberService;

    @BeforeEach
    void setUp() {
        memberDao = mock(MemberDao.class);
        memberService = new MemberServiceImpl(memberDao, passwordEncoder, mock(CreditService.class), new PasswordLimiter());
    }

    private SignupRequest signupRequest() {
        SignupRequest req = new SignupRequest();
        req.setPassword("password1234");
        req.setNickname("기림");
        req.setGender("F");
        req.setPhone("010-1234-5678");
        return req;
    }

    @Test
    void 회원가입하면_비밀번호는_암호화되어_저장된다() {
        when(memberDao.countByEmail("rim@ssafy.com")).thenReturn(0);

        memberService.signup(null, "rim@ssafy.com", signupRequest());

        verify(memberDao).insert(argThat(m ->
                !m.getPassword().equals("password1234")
                        && passwordEncoder.matches("password1234", m.getPassword())
                        && "F".equals(m.getGender())
                        && "01012345678".equals(m.getPhone())));
    }

    @Test
    void 이미_가입된_이메일이면_예외() {
        when(memberDao.countByEmail("rim@ssafy.com")).thenReturn(1);

        assertThatThrownBy(() -> memberService.signup(null, "rim@ssafy.com", signupRequest()))
                .isInstanceOf(DuplicateEmailException.class);
        verify(memberDao, never()).insert(any());
    }

    @Test
    void 비밀번호가_맞으면_로그인_성공() {
        Member saved = new Member();
        saved.setId(1L);
        saved.setEmail("rim@ssafy.com");
        saved.setPassword(passwordEncoder.encode("password1234"));
        saved.setNickname("기림");
        when(memberDao.selectByEmail("rim@ssafy.com")).thenReturn(saved);

        LoginRequest req = new LoginRequest();
        req.setEmail("rim@ssafy.com");
        req.setPassword("password1234");
        MemberResponse res = memberService.login(req, "127.0.0.1");

        assertThat(res.getId()).isEqualTo(1L);
        assertThat(res.getNickname()).isEqualTo("기림");
    }

    @Test
    void 비밀번호가_틀리면_로그인_실패() {
        Member saved = new Member();
        saved.setEmail("rim@ssafy.com");
        saved.setPassword(passwordEncoder.encode("password1234"));
        when(memberDao.selectByEmail("rim@ssafy.com")).thenReturn(saved);

        LoginRequest req = new LoginRequest();
        req.setEmail("rim@ssafy.com");
        req.setPassword("wrong-password");

        assertThatThrownBy(() -> memberService.login(req, "127.0.0.1"))
                .isInstanceOf(LoginFailException.class);
    }

    @Test
    void 없는_이메일이면_로그인_실패() {
        when(memberDao.selectByEmail(any())).thenReturn(null);

        LoginRequest req = new LoginRequest();
        req.setEmail("none@ssafy.com");
        req.setPassword("password1234");

        assertThatThrownBy(() -> memberService.login(req, "127.0.0.1"))
                .isInstanceOf(LoginFailException.class);
    }

    // 비교를 건너뛰면 답이 빨라서 가입 여부가 드러남
    @Test
    void 없는_이메일이어도_비밀번호를_비교한다() {
        PasswordEncoder spy = spy(passwordEncoder);
        MemberServiceImpl service = new MemberServiceImpl(memberDao, spy, mock(CreditService.class), new PasswordLimiter());
        LoginRequest req = new LoginRequest();
        req.setEmail("none@ssafy.com");
        req.setPassword("password1234");

        assertThatThrownBy(() -> service.login(req, "127.0.0.1")).isInstanceOf(LoginFailException.class);
        // 실제 회원과 같은 방식(BCrypt, 같은 세기)이라 걸리는 시간도 같음
        verify(spy).matches(eq("password1234"), startsWith("$2y$10$"));
        assertThat(passwordEncoder.encode("a")).startsWith("$2a$10$");
    }
}
