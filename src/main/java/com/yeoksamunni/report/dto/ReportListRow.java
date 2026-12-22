package com.yeoksamunni.report.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// 목록 조회용 (편집 개수, 대표 추천 상위 3개 이름을 "|"로 이어붙인 값)
@Getter
@Setter
@NoArgsConstructor
public class ReportListRow {
    private Long id;
    private String title;
    private String budget;
    private String memo;
    private LocalDateTime createdAt;
    private int editCount;
    private String topProcedures;
}
