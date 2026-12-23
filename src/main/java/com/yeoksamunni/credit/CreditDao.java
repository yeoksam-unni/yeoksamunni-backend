package com.yeoksamunni.credit;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CreditDao {

    // 회원 행을 잠금. 탈퇴했으면 null
    Long lockMember(Long memberId);

    int balance(Long memberId);

    // 같은 (type, refId)가 이미 있으면 아무것도 하지 않음
    int insertLedger(@Param("memberId") Long memberId, @Param("type") String type, @Param("amount") int amount,
                     @Param("reason") String reason, @Param("refId") String refId);

    // 크레딧이 생기기 전에 만든 회원에게도 기본 크레딧을 한 번 줌
    int grantMissing(@Param("signup") int signup, @Param("guest") int guest);

    List<CreditEntry> selectLedger(@Param("memberId") Long memberId, @Param("before") Long before, @Param("limit") int limit);

    CreditUse selectUse(@Param("memberId") Long memberId, @Param("feature") CreditFeature feature, @Param("key") String key);

    int insertUse(CreditUse use);

    int restartUse(CreditUse use);

    // PROCESSING일 때만 바꿈. 0이면 이미 끝났거나 환불된 것
    int endUse(@Param("use") CreditUse use, @Param("status") String status);

    List<CreditUse> selectAbandoned();
}
