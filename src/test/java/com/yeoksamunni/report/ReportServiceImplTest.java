package com.yeoksamunni.report;

import com.yeoksamunni.catalog.dao.CatalogDao;
import com.yeoksamunni.catalog.dto.ProcedureRow;
import com.yeoksamunni.common.exception.AiEngineException;
import com.yeoksamunni.common.exception.BadRequestException;
import com.yeoksamunni.common.exception.NotFoundException;
import com.yeoksamunni.credit.CreditService;
import com.yeoksamunni.face.dto.AiMood;
import com.yeoksamunni.face.dto.AiReport;
import com.yeoksamunni.face.service.AiEngineClient;
import com.yeoksamunni.recommend.dto.EditItem;
import com.yeoksamunni.report.dao.ReportDao;
import com.yeoksamunni.report.dto.*;
import com.yeoksamunni.report.service.ReportSaver;
import com.yeoksamunni.report.service.ReportServiceImpl;
import com.yeoksamunni.support.Photos;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ReportServiceImplTest {

    ReportDao reportDao;
    CatalogDao catalogDao;
    AiEngineClient ai;
    ReportServiceImpl reportService;

    @BeforeEach
    void setUp() {
        reportDao = mock(ReportDao.class);
        catalogDao = mock(CatalogDao.class);
        ai = mock(AiEngineClient.class);
        // 차감과 환불은 ReportCreditApiTest에서 확인. 여기서는 AI 호출만 그대로 실행
        CreditService credits = mock(CreditService.class);
        when(credits.use(any(), any(), any(), any())).thenAnswer(inv -> inv.<Supplier<?>>getArgument(3).get());
        when(credits.use(any(), any(), any(), any(), any())).thenAnswer(inv -> inv.<Supplier<?>>getArgument(3).get());
        reportService = new ReportServiceImpl(reportDao, catalogDao, ai, new ReportSaver(reportDao), credits);
    }

    private static ReportCreateRequest request(boolean consent, EditItem... edits) {
        return new ReportCreateRequest(List.of(edits), null, null, null, null, Photos.base64("jpg", 10, 10), null, consent);
    }

    private static EditItem edit(String code) {
        return new EditItem(code, new BigDecimal("6"));
    }

    private void aiAnswers() {
        when(catalogDao.selectProcedures()).thenReturn(List.of(procedure(1, "울쎄라"), procedure(2, "슈링크")));
        when(ai.pursuitMood(any(), isNull())).thenReturn(new AiMood("시크한 분위기를 원해요", List.of("시크"), "llm"));
        AiReport.Item item = new AiReport.Item("울쎄라", new BigDecimal("6.0"), "추천",
                new AiReport.Cost("80~130만원", "300샷 1회"), List.of(new AiReport.Because("F1_jaw_lift")),
                List.of(new AiReport.Alternative("슈링크", new BigDecimal("3.0"))));
        when(ai.report(any(), any(), eq("effect"), eq(List.of("시크")), any()))
                .thenReturn(new AiReport(List.of(item), Map.of("울쎄라", "턱선 편집과 잘 맞아요"), "요약"));
        doAnswer(inv -> { inv.<Report>getArgument(0).setId(10L); return 1; }).when(reportDao).insertReport(any());
        when(reportDao.selectByIdAndMember(10L, 1L)).thenReturn(new Report());
    }

    @Test
    @SuppressWarnings("unchecked")
    void 생성하면_AI_결과를_편집기록과_같이_저장한다() {
        aiAnswers();

        reportService.create(1L, request(false, edit("F1_jaw_lift")));

        ArgumentCaptor<Report> report = ArgumentCaptor.forClass(Report.class);
        verify(reportDao).insertReport(report.capture());
        assertThat(report.getValue().getTitle()).isEqualTo("나의 디자인"); // 소제목이 없을 때
        assertThat(report.getValue().getBudget()).isEqualTo("EFFECT");
        assertThat(report.getValue().getPursuitTypes()).isEqualTo("시크");

        ArgumentCaptor<List<ReportProcedure>> rows = ArgumentCaptor.forClass(List.class);
        verify(reportDao).insertProcedures(eq(10L), rows.capture());
        assertThat(rows.getValue()).hasSize(2);
        assertThat(rows.getValue().get(0).getReason()).isEqualTo("턱선 편집과 잘 맞아요");
        assertThat(rows.getValue().get(0).getCostText()).isEqualTo("80~130만원");
        assertThat(rows.getValue().get(1).getAlternativeOf()).isEqualTo(1L);
    }

    @Test
    void 동의하지_않으면_사진을_외부_AI로_보내지_않는다() {
        aiAnswers();

        reportService.create(1L, request(false, edit("F1_jaw_lift")));

        verify(ai, never()).nowMood(any());
    }

    @Test
    void 같은_필터가_두_번이면_400() {
        assertThatThrownBy(() -> reportService.create(1L, request(false, edit("F1_jaw_lift"), edit("F1_jaw_lift"))))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void 같은_분위기로_다른_문장_보기는_3번까지() {
        Report report = new Report();
        report.setPursuitTypes("시크");
        report.setPursuitRetry(3);
        when(reportDao.selectByIdAndMember(10L, 1L)).thenReturn(report);

        assertThatThrownBy(() -> reportService.updatePursuit(1L, 10L, new PursuitRequest(List.of("시크"), null)))
                .isInstanceOf(BadRequestException.class);

        // 직접 수정은 AI를 부르지 않아서 계속 가능
        reportService.updatePursuit(1L, 10L, new PursuitRequest(null, "내가 쓴 문장"));
        verifyNoInteractions(ai);
        assertThat(report.getPursuitLine()).isEqualTo("내가 쓴 문장");
    }

    @Test
    void 다른_문장_보기에서_AI가_실패하면_횟수를_돌려준다() {
        Report report = new Report();
        report.setPursuitTypes("시크");
        when(reportDao.selectByIdAndMember(10L, 1L)).thenReturn(report);
        when(reportDao.increasePursuitRetry(10L, 1L, 3)).thenReturn(1);
        when(ai.pursuitMood(any(), any())).thenThrow(new AiEngineException(HttpStatus.SERVICE_UNAVAILABLE, "꺼짐"));

        assertThatThrownBy(() -> reportService.updatePursuit(1L, 10L, new PursuitRequest(List.of("시크"), null)))
                .isInstanceOf(AiEngineException.class);
        verify(reportDao).decreasePursuitRetry(10L);
        verify(reportDao, never()).updatePursuit(any());
    }

    @Test
    void 남의_리포트는_404() {
        assertThatThrownBy(() -> reportService.getReport(2L, 10L)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> reportService.delete(2L, 10L)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> reportService.update(2L, 10L, new ReportUpdateRequest("제목", null)))
                .isInstanceOf(NotFoundException.class);
    }

    private static ProcedureRow procedure(long id, String name) {
        ProcedureRow row = new ProcedureRow();
        row.setId(id);
        row.setName(name);
        return row;
    }
}
