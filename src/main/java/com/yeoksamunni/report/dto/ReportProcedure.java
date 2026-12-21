package com.yeoksamunni.report.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

// report_procedure 저장용. alternativeOf가 null이면 대표 추천
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class ReportProcedure {
    private Long procedureId;
    private BigDecimal score;
    private int rankNo;
    private Long alternativeOf;
    private String reasonFilters;
}
