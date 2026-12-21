package com.yeoksamunni.report.service;

import com.yeoksamunni.report.dto.ReportCreateRequest;
import com.yeoksamunni.report.dto.ReportDetailResponse;
import com.yeoksamunni.report.dto.ReportSummaryResponse;

import java.util.List;

public interface ReportService {

    ReportDetailResponse create(Long memberId, ReportCreateRequest request);

    List<ReportSummaryResponse> getMyReports(Long memberId);

    ReportDetailResponse getReport(Long memberId, Long reportId);

    ReportDetailResponse updateMemo(Long memberId, Long reportId, String memo);

    void delete(Long memberId, Long reportId);
}
