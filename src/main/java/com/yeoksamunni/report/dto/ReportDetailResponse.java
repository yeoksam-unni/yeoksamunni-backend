package com.yeoksamunni.report.dto;

import com.yeoksamunni.recommend.dto.RecommendedProcedure;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

// 리포트 상세: 편집 기록 + 저장 시점의 추천 결과
public record ReportDetailResponse(Long id, String budget, String memo,
                                   LocalDateTime createdAt, LocalDateTime updatedAt,
                                   List<Edit> edits,
                                   List<RecommendedProcedure> recommendations) {

    public record Edit(String filterCode, String filterName, BigDecimal strength) {
        public static Edit from(ReportEditRow row) {
            return new Edit(row.getFilterCode(), row.getFilterName(), row.getStrength());
        }
    }
}
