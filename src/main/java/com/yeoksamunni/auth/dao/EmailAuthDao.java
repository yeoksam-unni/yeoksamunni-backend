package com.yeoksamunni.auth.dao;

import com.yeoksamunni.auth.dto.EmailPurpose;
import com.yeoksamunni.auth.dto.EmailVerification;
import com.yeoksamunni.auth.dto.SendStatus;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface EmailAuthDao {

    int insertCode(EmailVerification verification);

    EmailVerification selectLatest(@Param("email") String email, @Param("purpose") EmailPurpose purpose);

    int markSent(Long id);

    int markFailed(Long id);

    SendStatus selectSendStatus(Long id);

    // 아래 두 개는 조건에 맞을 때만 바뀜. 0이면 쓸 수 없는 코드
    int addAttempt(@Param("id") Long id, @Param("maxAttempts") int maxAttempts);

    int markUsed(Long id);

    int createLimitRow(String email);

    // 0이면 한도를 넘음
    int takeSend(@Param("email") String email, @Param("dailyLimit") int dailyLimit,
                 @Param("cooldownSeconds") int cooldownSeconds);

    int releaseCooldown(String email);

    int deleteOldCodes();

    int deleteOldLimits();
}
