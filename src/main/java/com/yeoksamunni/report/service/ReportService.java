package com.yeoksamunni.report.service;

import com.yeoksamunni.report.dto.PursuitRequest;
import com.yeoksamunni.report.dto.ReportCreateRequest;
import com.yeoksamunni.report.dto.ReportDetailResponse;
import com.yeoksamunni.report.dto.ReportSummaryResponse;
import com.yeoksamunni.report.dto.ReportUpdateRequest;

import java.util.List;

public interface ReportService {

    ReportDetailResponse create(Long memberId, ReportCreateRequest request);

    // 같은 요청 키로 여러 번 와도 한 번만 만듦. 키가 없으면 위와 같음
    ReportDetailResponse create(Long memberId, String requestKey, ReportCreateRequest request);

    List<ReportSummaryResponse> getMyReports(Long memberId);

    ReportDetailResponse getReport(Long memberId, Long reportId);

    ReportDetailResponse update(Long memberId, Long reportId, ReportUpdateRequest request);

    // 추구미 분위기나 문장 바꾸기
    ReportDetailResponse updatePursuit(Long memberId, Long reportId, PursuitRequest request);

    void delete(Long memberId, Long reportId);
}
