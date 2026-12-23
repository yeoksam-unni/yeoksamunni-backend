package com.yeoksamunni.guest;

import com.yeoksamunni.member.dto.Member;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface GuestDao {

    int insertGuest(Member member);

    int deleteOldGuests();

    int createUsage(@Param("memberId") Long memberId, @Param("feature") GuestFeature feature);

    // 0이면 한도를 넘음
    int takeUsage(@Param("memberId") Long memberId, @Param("feature") GuestFeature feature, @Param("limit") int limit);

    int refundUsage(@Param("memberId") Long memberId, @Param("feature") GuestFeature feature);
}
