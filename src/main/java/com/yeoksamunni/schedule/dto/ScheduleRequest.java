package com.yeoksamunni.schedule.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

// 일정 등록·수정. procedureId는 목록에 없는 일정이면 null
public record ScheduleRequest(
        Long procedureId,
        @NotBlank(message = "일정 이름을 입력해주세요")
        @Size(max = 50, message = "일정 이름은 50자 이하로 입력해주세요")
        String title,
        @NotNull(message = "날짜와 시간을 골라주세요")
        LocalDateTime scheduledAt,
        @Size(max = 500, message = "메모는 500자 이하로 입력해주세요")
        String memo
) {
}
