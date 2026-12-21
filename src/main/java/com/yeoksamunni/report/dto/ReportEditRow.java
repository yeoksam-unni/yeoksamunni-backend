package com.yeoksamunni.report.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

// 상세 조회용 편집 기록 (필터 이름 포함)
@Getter
@Setter
@NoArgsConstructor
public class ReportEditRow {
    private String filterCode;
    private String filterName;
    private BigDecimal strength;
}
