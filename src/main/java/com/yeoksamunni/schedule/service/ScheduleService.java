package com.yeoksamunni.schedule.service;

import com.yeoksamunni.catalog.dao.CatalogDao;
import com.yeoksamunni.common.exception.BadRequestException;
import com.yeoksamunni.common.exception.NotFoundException;
import com.yeoksamunni.schedule.dao.ScheduleDao;
import com.yeoksamunni.schedule.dto.Schedule;
import com.yeoksamunni.schedule.dto.ScheduleRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ScheduleService {

    private final ScheduleDao scheduleDao;
    private final CatalogDao catalogDao;

    // month가 있으면 그 달, 없으면 오늘부터 앞으로의 일정
    public List<Schedule> getSchedules(Long memberId, YearMonth month) {
        LocalDateTime from = month == null ? LocalDate.now().atStartOfDay() : month.atDay(1).atStartOfDay();
        LocalDateTime to = month == null ? from.plusYears(2) : from.plusMonths(1);
        return scheduleDao.selectBetween(memberId, from, to);
    }

    public Schedule create(Long memberId, ScheduleRequest request) {
        check(request);
        Schedule schedule = Schedule.of(null, memberId, request);
        scheduleDao.insert(schedule);
        return scheduleDao.selectByIdAndMember(schedule.getId(), memberId);
    }

    public Schedule update(Long memberId, Long id, ScheduleRequest request) {
        check(request);
        scheduleDao.update(Schedule.of(id, memberId, request));
        Schedule updated = scheduleDao.selectByIdAndMember(id, memberId);
        if (updated == null) {
            throw new NotFoundException("일정을 찾을 수 없습니다");
        }
        return updated;
    }

    public void delete(Long memberId, Long id) {
        if (scheduleDao.delete(id, memberId) == 0) {
            throw new NotFoundException("일정을 찾을 수 없습니다");
        }
    }

    private void check(ScheduleRequest request) {
        Long procedureId = request.procedureId();
        if (procedureId == null && (request.title() == null || request.title().isBlank())) {
            throw new BadRequestException("일정 이름을 입력해주세요");
        }
        if (procedureId != null && catalogDao.selectProcedure(procedureId) == null) {
            throw new BadRequestException("없는 시술입니다: " + procedureId);
        }
    }
}
