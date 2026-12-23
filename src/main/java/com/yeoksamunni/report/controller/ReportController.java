package com.yeoksamunni.report.controller;

import com.yeoksamunni.common.interceptor.LoginInterceptor;
import com.yeoksamunni.member.dto.MemberResponse;
import com.yeoksamunni.report.dto.PursuitRequest;
import com.yeoksamunni.report.dto.ReportCreateRequest;
import com.yeoksamunni.report.dto.ReportDetailResponse;
import com.yeoksamunni.report.dto.ReportSummaryResponse;
import com.yeoksamunni.report.dto.ReportUpdateRequest;
import com.yeoksamunni.report.service.ReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

// 상담 리포트 CRUD (전부 로그인 필요, 본인 것만)
@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    // 저장: 편집 기록 → 추천 계산 → 같이 저장. 같은 Idempotency-Key로 다시 오면 처음 만든 리포트를 돌려줌
    @PostMapping
    public ResponseEntity<ReportDetailResponse> create(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember,
            @RequestHeader(value = "Idempotency-Key", required = false) String requestKey,
            @Valid @RequestBody ReportCreateRequest request) {
        ReportDetailResponse created = reportService.create(loginMember.getId(), requestKey, request);
        return ResponseEntity.created(URI.create("/api/reports/" + created.id())).body(created);
    }

    // 내 리포트 목록 (최신순)
    @GetMapping
    public List<ReportSummaryResponse> myReports(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember) {
        return reportService.getMyReports(loginMember.getId());
    }

    // 상세
    @GetMapping("/{reportId}")
    public ReportDetailResponse detail(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember,
            @PathVariable Long reportId) {
        return reportService.getReport(loginMember.getId(), reportId);
    }

    // 소제목·메모 수정
    @PatchMapping("/{reportId}")
    public ReportDetailResponse update(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember,
            @PathVariable Long reportId,
            @Valid @RequestBody ReportUpdateRequest request) {
        return reportService.update(loginMember.getId(), reportId, request);
    }

    // 추구미 바꾸기: 분위기 다시 고르기, 다른 문장 보기, 직접 수정
    @PutMapping("/{reportId}/pursuit")
    public ReportDetailResponse updatePursuit(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember,
            @PathVariable Long reportId,
            @Valid @RequestBody PursuitRequest request) {
        return reportService.updatePursuit(loginMember.getId(), reportId, request);
    }

    // 삭제
    @DeleteMapping("/{reportId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember,
            @PathVariable Long reportId) {
        reportService.delete(loginMember.getId(), reportId);
    }
}
