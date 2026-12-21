package com.yeoksamunni.member.dao;

import com.yeoksamunni.member.dto.Member;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface MemberDao {

    int insert(Member member);

    Member selectByEmail(String email);

    Member selectById(Long id);

    int countByEmail(String email);
}
