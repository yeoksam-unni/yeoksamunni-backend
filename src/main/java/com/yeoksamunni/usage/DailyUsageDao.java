package com.yeoksamunni.usage;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface DailyUsageDao {

    int createRow(@Param("memberId") Long memberId, @Param("feature") DailyFeature feature);

    // 0이면 오늘 한도를 넘음
    int take(@Param("memberId") Long memberId, @Param("feature") DailyFeature feature, @Param("limit") int limit);

    int refund(@Param("memberId") Long memberId, @Param("feature") DailyFeature feature);
}
