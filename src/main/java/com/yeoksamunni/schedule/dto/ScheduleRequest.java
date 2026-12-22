package com.yeoksamunni.schedule.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

// 일정 등록·수정. procedureId는 목록에 없는 일정이면 null
// title은 시술을 골랐으면 비워도 됨 (비우면 '시술 이름 + 상담'으로 보여줌)
public record ScheduleRequest(
        Long procedureId,
        @Size(max = 50, message = "일정 이름은 50자 이하로 입력해주세요")
        String title,
        @NotNull(message = "날짜와 시간을 골라주세요")
        LocalDateTime scheduledAt,
        @Size(max = 500, message = "메모는 500자 이하로 입력해주세요")
        String memo
) {
}
