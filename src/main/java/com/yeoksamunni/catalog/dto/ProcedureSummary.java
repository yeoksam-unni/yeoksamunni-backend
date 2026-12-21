package com.yeoksamunni.catalog.dto;

// 목록·추천에서 쓰는 시술 요약
public record ProcedureSummary(Long id, String name, String category, String pickGroup,
                               Integer priceMin, Integer priceMax) {

    public static ProcedureSummary from(ProcedureRow row) {
        return new ProcedureSummary(row.getId(), row.getName(), row.getCategory(), row.getPickGroup(),
                row.getPriceMin(), row.getPriceMax());
    }
}
