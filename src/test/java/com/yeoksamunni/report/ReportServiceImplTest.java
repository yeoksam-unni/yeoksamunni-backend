package com.yeoksamunni.report;

import com.yeoksamunni.catalog.dto.ProcedureSummary;
import com.yeoksamunni.common.exception.NotFoundException;
import com.yeoksamunni.recommend.dto.Budget;
import com.yeoksamunni.recommend.dto.EditItem;
import com.yeoksamunni.recommend.dto.RecommendedProcedure;
import com.yeoksamunni.recommend.service.RecommendService;
import com.yeoksamunni.report.dao.ReportDao;
import com.yeoksamunni.report.dto.*;
import com.yeoksamunni.report.service.ReportServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ReportServiceImplTest {

    ReportDao reportDao;
    RecommendService recommendService;
    ReportServiceImpl reportService;

    @BeforeEach
    void setUp() {
        reportDao = mock(ReportDao.class);
        recommendService = mock(RecommendService.class);
        reportService = new ReportServiceImpl(reportDao, recommendService);
    }

    private static ProcedureSummary proc(long id, String name) {
        return new ProcedureSummary(id, name, "리프팅", "리프팅 장비", 10, 20);
    }

    @Test
    @SuppressWarnings("unchecked")
    void 저장하면_편집기록과_대표_대안_추천을_같이_저장한다() {
        List<EditItem> edits = List.of(new EditItem("F1_jaw_lift", new BigDecimal("4")));
        RecommendedProcedure rec = new RecommendedProcedure(proc(1, "울쎄라"), new BigDecimal("4.00"),
                List.of("F1_jaw_lift"),
                List.of(new RecommendedProcedure.Alternative(proc(2, "슈링크"), new BigDecimal("2.00"))));
        when(recommendService.recommend(edits, Budget.EFFECT)).thenReturn(List.of(rec));
        doAnswer(inv -> { inv.<Report>getArgument(0).setId(10L); return 1; })
                .when(reportDao).insertReport(any());
        Report saved = new Report();
        saved.setId(10L);
        saved.setBudget("EFFECT");
        when(reportDao.selectByIdAndMember(10L, 1L)).thenReturn(saved);

        reportService.create(1L, new ReportCreateRequest(edits, null, "턱선 상담"));

        ArgumentCaptor<Report> report = ArgumentCaptor.forClass(Report.class);
        verify(reportDao).insertReport(report.capture());
        assertThat(report.getValue().getMemberId()).isEqualTo(1L);
        assertThat(report.getValue().getBudget()).isEqualTo("EFFECT"); // budget 없으면 EFFECT
        verify(reportDao).insertEdits(10L, edits);

        ArgumentCaptor<List<ReportProcedure>> items = ArgumentCaptor.forClass(List.class);
        verify(reportDao).insertProcedures(eq(10L), items.capture());
        assertThat(items.getValue()).hasSize(2);
        assertThat(items.getValue().get(0).getAlternativeOf()).isNull();
        assertThat(items.getValue().get(0).getReasonFilters()).isEqualTo("F1_jaw_lift");
        assertThat(items.getValue().get(1).getAlternativeOf()).isEqualTo(1L);
    }

    @Test
    void 남의_리포트는_404() {
        when(reportDao.selectByIdAndMember(10L, 2L)).thenReturn(null);

        assertThatThrownBy(() -> reportService.getReport(2L, 10L))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void 남의_리포트는_수정_삭제도_404() {
        when(reportDao.updateMemo(10L, 2L, "x")).thenReturn(0);
        when(reportDao.delete(10L, 2L)).thenReturn(0);

        assertThatThrownBy(() -> reportService.updateMemo(2L, 10L, "x")).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> reportService.delete(2L, 10L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void 상세는_대표_아래에_대안을_붙인다() {
        Report saved = new Report();
        saved.setId(10L);
        saved.setBudget("VALUE");
        when(reportDao.selectByIdAndMember(10L, 1L)).thenReturn(saved);
        when(reportDao.selectEdits(10L)).thenReturn(List.of());
        when(reportDao.selectProcedures(10L)).thenReturn(List.of(
                procRow(2, "슈링크", "2.00", 1, null, "F1_jaw_lift"),
                procRow(1, "울쎄라", "4.00", 1, 2L, null),
                procRow(19, "턱 보톡스", "3.00", 2, null, "F3_square_jaw")));

        ReportDetailResponse detail = reportService.getReport(1L, 10L);

        assertThat(detail.recommendations()).extracting(r -> r.procedure().name())
                .containsExactly("슈링크", "턱 보톡스");
        assertThat(detail.recommendations().get(0).alternatives()).extracting(a -> a.procedure().name())
                .containsExactly("울쎄라");
        assertThat(detail.recommendations().get(0).reasonFilters()).containsExactly("F1_jaw_lift");
    }

    private static ReportProcedureRow procRow(long id, String name, String score, int rank,
                                              Long altOf, String reasons) {
        ReportProcedureRow r = new ReportProcedureRow();
        r.setProcedureId(id);
        r.setName(name);
        r.setScore(new BigDecimal(score));
        r.setRankNo(rank);
        r.setAlternativeOf(altOf);
        r.setReasonFilters(reasons);
        return r;
    }
}
