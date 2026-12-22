package com.yeoksamunni.schedule.dao;

import com.yeoksamunni.schedule.dto.Schedule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface ScheduleDao {

    // from 이상 to 미만 (날짜순)
    List<Schedule> selectBetween(@Param("memberId") Long memberId,
                                 @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    Schedule selectByIdAndMember(@Param("id") Long id, @Param("memberId") Long memberId);

    int insert(Schedule schedule);

    int update(Schedule schedule);

    int delete(@Param("id") Long id, @Param("memberId") Long memberId);
}
