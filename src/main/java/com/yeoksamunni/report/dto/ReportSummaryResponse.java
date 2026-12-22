package com.yeoksamunni.report.dto;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

// 내 리포트 목록 한 줄
public record ReportSummaryResponse(Long id, String title, String budget, String memo, LocalDateTime createdAt,
                                    int editCount, List<String> topProcedures) {

    public static ReportSummaryResponse from(ReportListRow row) {
        List<String> top = row.getTopProcedures() == null
                ? List.of()
                : Arrays.asList(row.getTopProcedures().split("\\|"));
        return new ReportSummaryResponse(row.getId(), row.getTitle(), row.getBudget(), row.getMemo(), row.getCreatedAt(),
                row.getEditCount(), top);
    }
}
