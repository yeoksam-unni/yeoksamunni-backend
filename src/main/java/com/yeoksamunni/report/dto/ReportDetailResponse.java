package com.yeoksamunni.report.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

// 리포트 상세 (주미님 노션 'AI 기능 - 리포트' 구성)
public record ReportDetailResponse(Long id, String title, String budget, String memo,
                                   LocalDateTime createdAt, LocalDateTime updatedAt,
                                   String faceShape, String nowMood, Pursuit pursuit, String summary,
                                   List<Edit> edits,
                                   List<Recommendation> recommendations,
                                   List<ReportQuestion> questions,
                                   String notice) {

    // retryLeft: '다른 문장 보기'를 더 누를 수 있는 횟수
    public record Pursuit(List<String> types, String line, int retryLeft) {
    }

    public record Edit(String filterCode, String filterName, BigDecimal strength) {
        public static Edit from(ReportEditRow row) {
            return new Edit(row.getFilterCode(), row.getFilterName(), row.getStrength());
        }
    }

    // cost: 대략적 비용, duration: 유지기간, downtime: 회복기간. alternatives: 비슷한 시술 이름
    public record Recommendation(Long procedureId, String name, String category, String level, BigDecimal score,
                                 String reason, List<String> reasonFilters,
                                 String cost, String costBasis, String duration, String downtime,
                                 List<String> alternatives) {
    }
}
