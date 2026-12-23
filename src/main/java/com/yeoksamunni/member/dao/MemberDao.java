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

    LoginState selectLoginState(Long id);
}
