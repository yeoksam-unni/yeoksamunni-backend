package com.yeoksamunni.recommend.dto;

import com.yeoksamunni.catalog.dto.ProcedureSummary;

import java.math.BigDecimal;
import java.util.List;

/**
 * 추천 시술 한 개.
 * reasonFilters: 이 시술 점수에 기여한 필터 코드 (화면의 "이 편집 때문에 추천")
 * alternatives: 같은 그룹이라 대표에서 빠진 시술 (점수 높은 순)
 */
public record RecommendedProcedure(ProcedureSummary procedure,
                                   BigDecimal score,
                                   List<String> reasonFilters,
                                   List<Alternative> alternatives) {

    public record Alternative(ProcedureSummary procedure, BigDecimal score) {
    }
}
