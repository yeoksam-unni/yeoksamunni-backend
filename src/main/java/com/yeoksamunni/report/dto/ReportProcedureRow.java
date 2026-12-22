package com.yeoksamunni.report.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

// 상세 조회용 추천 시술 (시술 정보 조인)
@Getter
@Setter
@NoArgsConstructor
public class ReportProcedureRow {
    private Long procedureId;
    private String name;
    private String category;
    private String durationText;
    private String downtimeText;
    private Integer priceMin;
    private Integer priceMax;
    private BigDecimal score;
    private int rankNo;
    private Long alternativeOf;
    private String reasonFilters;
    private String level;
    private String reason;
    private String costText;
    private String costBasis;
}
