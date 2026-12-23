package com.yeoksamunni.chat.service;

import com.yeoksamunni.chat.dao.ChatDao;
import com.yeoksamunni.chat.dto.ChatMessage;
import com.yeoksamunni.chat.dto.ChatResponse;
import com.yeoksamunni.common.exception.NotFoundException;
import com.yeoksamunni.credit.CreditFeature;
import com.yeoksamunni.credit.CreditService;
import com.yeoksamunni.face.dto.AiAnswer;
import com.yeoksamunni.face.service.AiEngineClient;
import com.yeoksamunni.report.dao.ReportDao;
import com.yeoksamunni.report.dto.ReportDetailResponse;
import com.yeoksamunni.report.dto.ReportQuestion;
import com.yeoksamunni.report.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// 리포트에 대해 물어보는 시술 챗봇과, 그 대화로 만드는 '피부과에서 물어볼 질문'
@Service
@RequiredArgsConstructor
public class ChatService {

    private static final int BASIC_PROCEDURES = 3;      // 기본 질문을 만들 추천 시술 수 (시술마다 질문 2개)

    private final ChatDao chatDao;
    private final ReportDao reportDao;
    private final AiEngineClient aiEngineClient;
    private final ReportService reportService;
    private final TransactionTemplate transaction;
    private final CreditService creditService;

    public List<ChatResponse> getMessages(Long memberId, Long reportId) {
        checkMine(memberId, reportId);
        return chatDao.selectByReport(reportId).stream().map(ChatResponse::from).toList();
    }

    // requestKey: 같은 키로 다시 보내면 AI를 부르거나 차감하지 않고 저장된 답을 돌려줌 (없어도 됨)
    public ChatResponse ask(Long memberId, Long reportId, String requestKey, String question) {
        ReportDetailResponse report = reportService.getReport(memberId, reportId);     // 본인 리포트가 아니면 404
        String key = requestKey == null || requestKey.isBlank() ? null : requestKey.strip();
        ChatMessage saved = key == null ? null : chatDao.selectByRequestKey(reportId, key);
        if (saved != null) {
            return ChatResponse.from(saved);
        }
        // 답을 저장하지 못해도 환불되도록 저장까지 묶음
        return creditService.use(memberId, CreditFeature.CHAT, key, () -> answer(report, key, question));
    }

    private ChatResponse answer(ReportDetailResponse report, String requestKey, String question) {
        Long reportId = report.id();
        List<ChatMessage> past = chatDao.selectByReport(reportId);

        // "그럼 3회는?"처럼 이어지는 질문을 이해하도록 최근 대화 2개와 직전 시술을 같이 보냄
        List<Map<String, String>> history = past.stream()
                .skip(Math.max(0, past.size() - 2))
                .map(m -> Map.of("question", m.getQuestion(), "answer", m.getAnswer()))
                .toList();
        List<Long> lastIds = past.isEmpty() ? List.of() : ids(past.getLast());
        // "울쎄라 하면 제 추구미에 가까워질까요?"에 답하도록 리포트의 추구미·편집·추천 시술도 같이 보냄
        AiAnswer ai = aiEngineClient.ask(question.strip(), lastIds.size() == 1 ? lastIds.getFirst() : null, history,
                reportContext(report));

        ChatMessage message = new ChatMessage();
        message.setReportId(reportId);
        message.setRequestKey(requestKey);
        message.setQuestion(ai.maskedQuestion());       // 전화번호 등을 가린 질문만 저장
        message.setAnswer(ai.answer());
        message.setStatus(ai.status());
        message.setProcedureIds(ai.procedureIds().stream().map(String::valueOf).collect(Collectors.joining(",")));
        message.setSources(ai.evidence().stream()
                .flatMap(e -> e.sources().stream())
                .map(s -> s.sourceName() + "\t" + s.sourceUrl())
                .distinct()
                .limit(5)
                .collect(Collectors.joining("\n")));
        chatDao.insert(message);
        return ChatResponse.from(message);
    }

    // 챗봇에서 한 질문을 상담 질문으로 정리. 질문이 없었으면 추천 시술마다 기본 질문 2개를 넣음
    public List<ReportQuestion> makeQuestions(Long memberId, Long reportId) {
        checkMine(memberId, reportId);

        List<ReportQuestion> questions = clinicQuestions(chatDao.selectByReport(reportId).stream()
                .map(m -> turn(m.getQuestion(), m.getStatus(), ids(m)))
                .toList(), false);
        if (questions.isEmpty()) {
            questions = clinicQuestions(basicTurns(reportId), true);
        }

        List<ReportQuestion> result = questions;
        transaction.executeWithoutResult(status -> {
            reportDao.deleteQuestions(reportId);
            if (!result.isEmpty()) {
                reportDao.insertQuestions(reportId, result);
            }
        });
        return result;
    }

    private List<ReportQuestion> clinicQuestions(List<Map<String, Object>> chat, boolean basic) {
        if (chat.isEmpty()) {
            return List.of();
        }
        return aiEngineClient.clinicQuestions(chat).questions().stream()
                .map(q -> new ReportQuestion(q.question(), basic))
                .toList();
    }

    private List<Map<String, Object>> basicTurns(Long reportId) {
        return reportDao.selectProcedures(reportId).stream()
                .filter(p -> p.getAlternativeOf() == null)
                .limit(BASIC_PROCEDURES)
                .flatMap(p -> Stream.of(
                        turn(p.getName() + " 몇 번 받아야 해요?", "ok", List.of(p.getProcedureId())),
                        turn(p.getName() + " 부작용이 있어요?", "ok", List.of(p.getProcedureId()))))
                .toList();
    }

    // AI 서버 /rag/ask의 report 형식. 추천 이유의 필터 코드는 화면에 보이는 필터 이름으로 바꿈
    static Map<String, Object> reportContext(ReportDetailResponse report) {
        List<ReportDetailResponse.Edit> edits = report.edits() == null ? List.of() : report.edits();
        Map<String, String> filterNames = new HashMap<>();
        edits.forEach(e -> filterNames.put(e.filterCode(), e.filterName()));

        Map<String, Object> context = new HashMap<>();
        if (report.pursuit() != null) {
            context.put("pursuit_types", report.pursuit().types());
            context.put("pursuit_line", report.pursuit().line());
        }
        context.put("now_mood", report.nowMood());
        context.put("face_shape", report.faceShape());
        context.put("edits", edits.stream()
                .filter(e -> e.filterName() != null && e.strength() != null)
                .map(e -> Map.of("name", e.filterName(), "strength", e.strength()))
                .toList());
        context.put("recommendations", (report.recommendations() == null ? List.<ReportDetailResponse.Recommendation>of()
                : report.recommendations()).stream()
                .map(r -> {
                    Map<String, Object> item = new HashMap<>();
                    item.put("procedure_id", r.procedureId());
                    item.put("name", r.name());
                    item.put("level", r.level());
                    item.put("reason", r.reason());
                    item.put("reason_filters", r.reasonFilters() == null ? List.of() : r.reasonFilters().stream()
                            .map(code -> filterNames.getOrDefault(code, code)).distinct().toList());
                    item.put("alternatives", r.alternatives() == null ? List.of() : r.alternatives());
                    return item;
                })
                .toList());
        return context;
    }

    private static Map<String, Object> turn(String question, String status, List<Long> procedureIds) {
        return Map.of("question", question, "status", status, "procedure_ids", procedureIds);
    }

    private static List<Long> ids(ChatMessage message) {
        String joined = message.getProcedureIds();
        return joined == null || joined.isEmpty() ? List.of()
                : Arrays.stream(joined.split(",")).map(Long::valueOf).toList();
    }

    private void checkMine(Long memberId, Long reportId) {
        if (reportDao.selectByIdAndMember(reportId, memberId) == null) {
            throw new NotFoundException("리포트를 찾을 수 없습니다");
        }
    }
}
