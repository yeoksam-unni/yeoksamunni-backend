package com.yeoksamunni.report.dto;

import lombok.Getter;
import lombok.Setter;

// report_request 한 줄: 요청 키의 처리 상태
@Getter
@Setter
public class ReportRequestRow {
    private String status;      // PROCESSING, COMPLETED, FAILED
    private String bodyHash;
    private Long reportId;
}
