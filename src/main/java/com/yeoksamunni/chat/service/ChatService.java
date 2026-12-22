package com.yeoksamunni.chat.service;

import com.yeoksamunni.chat.dao.ChatDao;
import com.yeoksamunni.chat.dto.ChatMessage;
import com.yeoksamunni.chat.dto.ChatResponse;
import com.yeoksamunni.common.exception.NotFoundException;
import com.yeoksamunni.face.dto.AiAnswer;
import com.yeoksamunni.face.service.AiEngineClient;
import com.yeoksamunni.report.dao.ReportDao;
import com.yeoksamunni.report.dto.ReportQuestion;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Arrays;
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
    private final TransactionTemplate transaction;

    public List<ChatResponse> getMessages(Long memberId, Long reportId) {
        checkMine(memberId, reportId);
        return chatDao.selectByReport(reportId).stream().map(ChatResponse::from).toList();
    }

    public ChatResponse ask(Long memberId, Long reportId, String question) {
        checkMine(memberId, reportId);
        List<ChatMessage> past = chatDao.selectByReport(reportId);

        // "그럼 3회는?"처럼 이어지는 질문을 이해하도록 최근 대화 2개와 직전 시술을 같이 보냄
        List<Map<String, String>> history = past.stream()
                .skip(Math.max(0, past.size() - 2))
                .map(m -> Map.of("question", m.getQuestion(), "answer", m.getAnswer()))
                .toList();
        List<Long> lastIds = past.isEmpty() ? List.of() : ids(past.getLast());
        AiAnswer ai = aiEngineClient.ask(question.strip(), lastIds.size() == 1 ? lastIds.getFirst() : null, history);

        ChatMessage message = new ChatMessage();
        message.setReportId(reportId);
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
