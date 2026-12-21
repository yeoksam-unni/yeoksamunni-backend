package com.yeoksamunni.report.service;

import com.yeoksamunni.catalog.dto.ProcedureSummary;
import com.yeoksamunni.common.exception.NotFoundException;
import com.yeoksamunni.recommend.dto.Budget;
import com.yeoksamunni.recommend.dto.RecommendedProcedure;
import com.yeoksamunni.recommend.service.RecommendService;
import com.yeoksamunni.report.dao.ReportDao;
import com.yeoksamunni.report.dto.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class ReportServiceImpl implements ReportService {

    private final ReportDao reportDao;
    private final RecommendService recommendService;

    @Override
    @Transactional
    public ReportDetailResponse create(Long memberId, ReportCreateRequest request) {
        Budget budget = request.budget() == null ? Budget.EFFECT : request.budget();

        // 1. 추천 계산 (없는 필터·중복 필터는 여기서 400)
        List<RecommendedProcedure> recommendations = recommendService.recommend(request.edits(), budget);

        // 2. 리포트 본체 저장 → id 생성
        Report report = new Report();
        report.setMemberId(memberId);
        report.setBudget(budget.name());
        report.setMemo(request.memo());
        reportDao.insertReport(report);

        // 3. 편집 기록, 추천 결과(대표 + 대안) 저장
        reportDao.insertEdits(report.getId(), request.edits());
        List<ReportProcedure> items = toReportProcedures(recommendations);
        if (!items.isEmpty()) {
            reportDao.insertProcedures(report.getId(), items);
        }

        return getReport(memberId, report.getId());
    }

    @Override
    public List<ReportSummaryResponse> getMyReports(Long memberId) {
        return reportDao.selectByMember(memberId).stream()
                .map(ReportSummaryResponse::from)
                .toList();
    }

    @Override
    public ReportDetailResponse getReport(Long memberId, Long reportId) {
        Report report = findMine(memberId, reportId);

        List<ReportDetailResponse.Edit> edits = reportDao.selectEdits(reportId).stream()
                .map(ReportDetailResponse.Edit::from)
                .toList();

        return new ReportDetailResponse(report.getId(), report.getBudget(), report.getMemo(),
                report.getCreatedAt(), report.getUpdatedAt(), edits,
                toRecommendations(reportDao.selectProcedures(reportId)));
    }

    @Override
    @Transactional
    public ReportDetailResponse updateMemo(Long memberId, Long reportId, String memo) {
        if (reportDao.updateMemo(reportId, memberId, memo) == 0) {
            throw new NotFoundException("리포트를 찾을 수 없습니다");
        }
        return getReport(memberId, reportId);
    }

    @Override
    @Transactional
    public void delete(Long memberId, Long reportId) {
        if (reportDao.delete(reportId, memberId) == 0) {
            throw new NotFoundException("리포트를 찾을 수 없습니다");
        }
    }

    // 남의 리포트도 404로 처리 (있는지 없는지 알려주지 않음)
    private Report findMine(Long memberId, Long reportId) {
        Report report = reportDao.selectByIdAndMember(reportId, memberId);
        if (report == null) {
            throw new NotFoundException("리포트를 찾을 수 없습니다");
        }
        return report;
    }

    // 추천 결과 → 저장용 행 (대표는 rankNo 순서, 대안은 alternativeOf에 대표 시술 id)
    static List<ReportProcedure> toReportProcedures(List<RecommendedProcedure> recommendations) {
        List<ReportProcedure> items = new ArrayList<>();
        int rank = 1;
        for (RecommendedProcedure rec : recommendations) {
            Long mainId = rec.procedure().id();
            items.add(new ReportProcedure(mainId, rec.score(), rank, null, String.join(",", rec.reasonFilters())));
            int altRank = 1;
            for (RecommendedProcedure.Alternative alt : rec.alternatives()) {
                items.add(new ReportProcedure(alt.procedure().id(), alt.score(), altRank++, mainId, null));
            }
            rank++;
        }
        return items;
    }

    // 저장된 행 → 응답 (대표 아래에 대안을 붙임)
    static List<RecommendedProcedure> toRecommendations(List<ReportProcedureRow> rows) {
        Map<Long, List<RecommendedProcedure.Alternative>> altsByMain = new HashMap<>();
        for (ReportProcedureRow row : rows) {
            if (row.getAlternativeOf() != null) {
                altsByMain.computeIfAbsent(row.getAlternativeOf(), k -> new ArrayList<>())
                        .add(new RecommendedProcedure.Alternative(summary(row), row.getScore()));
            }
        }

        return rows.stream()
                .filter(row -> row.getAlternativeOf() == null)
                .sorted(Comparator.comparingInt(ReportProcedureRow::getRankNo))
                .map(row -> new RecommendedProcedure(summary(row), row.getScore(), splitReasons(row.getReasonFilters()),
                        altsByMain.getOrDefault(row.getProcedureId(), List.of())))
                .toList();
    }

    private static List<String> splitReasons(String joined) {
        return joined == null || joined.isBlank() ? List.of() : List.of(joined.split(","));
    }

    private static ProcedureSummary summary(ReportProcedureRow row) {
        return new ProcedureSummary(row.getProcedureId(), row.getName(), row.getCategory(),
                row.getPickGroup(), row.getPriceMin(), row.getPriceMax());
    }
}
