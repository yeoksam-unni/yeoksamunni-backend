package com.yeoksamunni.schedule.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// schedule 테이블 한 줄 + 시술 정보 (유지기간, 회복기간)
@Getter
@Setter
@NoArgsConstructor
public class Schedule {
    private Long id;
    @JsonIgnore
    private Long memberId;
    private Long procedureId;
    private String title;
    private LocalDateTime scheduledAt;
    private String memo;
    private String procedureName;
    private String durationText;
    private String downtimeText;

    public static Schedule of(Long id, Long memberId, ScheduleRequest request) {
        Schedule schedule = new Schedule();
        schedule.setId(id);
        schedule.setMemberId(memberId);
        schedule.setProcedureId(request.procedureId());
        schedule.setTitle(request.title().strip());
        schedule.setScheduledAt(request.scheduledAt());
        schedule.setMemo(request.memo());
        return schedule;
    }
}
