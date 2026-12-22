package com.yeoksamunni.report.service;

import com.yeoksamunni.report.dto.PursuitRequest;
import com.yeoksamunni.report.dto.ReportCreateRequest;
import com.yeoksamunni.report.dto.ReportDetailResponse;
import com.yeoksamunni.report.dto.ReportSummaryResponse;
import com.yeoksamunni.report.dto.ReportUpdateRequest;

import java.util.List;

public interface ReportService {

    ReportDetailResponse create(Long memberId, ReportCreateRequest request);

    List<ReportSummaryResponse> getMyReports(Long memberId);

    ReportDetailResponse getReport(Long memberId, Long reportId);

    ReportDetailResponse update(Long memberId, Long reportId, ReportUpdateRequest request);

    // 추구미 분위기나 문장 바꾸기
    ReportDetailResponse updatePursuit(Long memberId, Long reportId, PursuitRequest request);

    void delete(Long memberId, Long reportId);
}
