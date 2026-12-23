package com.yeoksamunni.member.dao;

import com.yeoksamunni.member.dto.LoginState;
import com.yeoksamunni.member.dto.Member;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

@Mapper
public interface MemberDao {

    int insert(Member member);

    int convertGuest(Member member);

    Member selectByEmail(String email);

    Member selectById(Long id);

    int countByEmail(String email);

    int updatePassword(@Param("email") String email, @Param("password") String password,
                       @Param("changedAt") LocalDateTime changedAt);

    // 게스트는 바꾸지 않음
    int updatePhone(@Param("id") Long id, @Param("phone") String phone);

    // 탈퇴. 리포트·일정·글·댓글은 외래 키(ON DELETE CASCADE)로 같이 지워짐
    int delete(Long id);

    int deleteEmailCodes(String email);

    // 모든 기기의 로그인 세션. principal은 LoginSession이 저장한 회원 id
    int deleteSessions(String principal);

    LoginState selectLoginState(Long id);
}
