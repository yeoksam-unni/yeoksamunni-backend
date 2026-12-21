package com.yeoksamunni.catalog.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

// filter_procedure 한 줄 + 연결된 시술 정보 (추천 계산과 필터별 시술 조회에 같이 씀)
@Getter
@Setter
@NoArgsConstructor
public class FilterProcedureRow {
    private String filterCode;
    private BigDecimal weight;
    private String condType;   // null / STRENGTH_GTE / STRENGTH_LT / BUDGET
    private String condValue;

    private Long procedureId;
    private String procedureName;
    private String category;
    private String pickGroup;
    private Integer priceMin;
    private Integer priceMax;
}
