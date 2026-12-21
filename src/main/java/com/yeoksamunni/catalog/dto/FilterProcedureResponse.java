package com.yeoksamunni.catalog.dto;

import java.math.BigDecimal;

// 필터 하나에 연결된 시술 + 가중치와 조건 (예: 강도 3 이상이면 1.0)
public record FilterProcedureResponse(Long procedureId, String procedureName, String category,
                                      BigDecimal weight, String condType, String condValue,
                                      Integer priceMin, Integer priceMax) {

    public static FilterProcedureResponse from(FilterProcedureRow row) {
        return new FilterProcedureResponse(row.getProcedureId(), row.getProcedureName(), row.getCategory(),
                row.getWeight(), row.getCondType(), row.getCondValue(), row.getPriceMin(), row.getPriceMax());
    }
}
