package com.yeoksamunni.schedule.controller;

import com.yeoksamunni.common.interceptor.LoginInterceptor;
import com.yeoksamunni.member.dto.MemberResponse;
import com.yeoksamunni.schedule.dto.Schedule;
import com.yeoksamunni.schedule.dto.ScheduleRequest;
import com.yeoksamunni.schedule.service.ScheduleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.util.List;

// 시술 일정 (전부 로그인 필요, 본인 것만)
@RestController
@RequestMapping("/api/schedules")
@RequiredArgsConstructor
public class ScheduleController {

    private final ScheduleService scheduleService;

    // ?month=2026-12 → 그 달의 일정, 없으면 다가오는 일정
    @GetMapping
    public List<Schedule> list(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return scheduleService.getSchedules(loginMember.getId(), month);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Schedule create(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember,
            @Valid @RequestBody ScheduleRequest request) {
        return scheduleService.create(loginMember.getId(), request);
    }

    @PutMapping("/{id}")
    public Schedule update(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember,
            @PathVariable Long id,
            @Valid @RequestBody ScheduleRequest request) {
        return scheduleService.update(loginMember.getId(), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember,
            @PathVariable Long id) {
        scheduleService.delete(loginMember.getId(), id);
    }
}
