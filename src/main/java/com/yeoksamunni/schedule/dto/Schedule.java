package com.yeoksamunni.schedule.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// schedule 테이블 한 줄 + 시술 정보 (유지기간, 회복기간)
// title: 화면에 보일 이름 (customTitle이 없으면 '시술 이름 + 상담'. 시술 이름이 바뀌면 같이 바뀜)
// customTitle: 사용자가 직접 쓴 이름. 비우면 null
@Getter
@Setter
@NoArgsConstructor
public class Schedule {
    private Long id;
    @JsonIgnore
    private Long memberId;
    private Long procedureId;
    private String title;
    private String customTitle;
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
        String title = request.title() == null ? "" : request.title().strip();
        schedule.setCustomTitle(title.isEmpty() ? null : title);
        schedule.setScheduledAt(request.scheduledAt());
        schedule.setMemo(request.memo());
        return schedule;
    }
}
