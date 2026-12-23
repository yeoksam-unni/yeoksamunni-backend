package com.yeoksamunni.report.service;

import com.yeoksamunni.catalog.dao.CatalogDao;
import com.yeoksamunni.catalog.dto.ProcedureRow;
import com.yeoksamunni.common.exception.AiEngineException;
import com.yeoksamunni.common.exception.ApiException;
import com.yeoksamunni.common.exception.BadRequestException;
import com.yeoksamunni.common.exception.NotFoundException;
import com.yeoksamunni.credit.CreditFeature;
import com.yeoksamunni.credit.CreditService;
import com.yeoksamunni.face.dto.AiFaceShape;
import com.yeoksamunni.face.dto.AiMood;
import com.yeoksamunni.face.dto.AiReport;
import com.yeoksamunni.face.service.AiEngineClient;
import com.yeoksamunni.face.service.PhotoCheck;
import com.yeoksamunni.gmskey.CurrentGmsKey;
import com.yeoksamunni.recommend.dto.Budget;
import com.yeoksamunni.recommend.dto.EditItem;
import com.yeoksamunni.report.dao.ReportDao;
import com.yeoksamunni.report.dto.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReportServiceImpl implements ReportService {

    static final int PURSUIT_RETRY_LIMIT = 3;       // AI 호출 비용이 들어서 제한
    private static final int REQUEST_KEY_MAX = 64;   // report_request.request_key 길이
    private static final String NOTICE =
            "의학적 진단이 아닌 참고 정보예요. 비용과 효과는 병원과 개인에 따라 다를 수 있어요. 시술 여부는 의료진과 상담해 주세요.";

    private final ReportDao reportDao;
    private final CatalogDao catalogDao;
    private final AiEngineClient aiEngineClient;
    private final ReportSaver reportSaver;
    private final CreditService credits;

    @Override
    public ReportDetailResponse create(Long memberId, ReportCreateRequest request) {
        Long id = credits.use(memberId, CreditFeature.REPORT, null, () -> generate(memberId, null, request));
        return getReport(memberId, id);
    }

    // AI를 기다리는 동안 DB 연결을 잡지 않고, 키가 바로 커밋되도록 @Transactional을 붙이지 않음
    @Override
    public ReportDetailResponse create(Long memberId, String requestKey, ReportCreateRequest request) {
        if (isBlank(requestKey)) {
            return create(memberId, request);
        }
        String key = requestKey.strip();
        if (key.length() > REQUEST_KEY_MAX) {
            throw new BadRequestException("요청 키는 " + REQUEST_KEY_MAX + "자 이하로 보내주세요");
        }
        String hash = hash(request);

        // 1. AI를 부르기 전에 키부터 잡음. 동시에 와도 1건만 성공
        try {
            reportDao.insertRequest(memberId, key, hash);
        } catch (DuplicateKeyException e) {
            ReportRequestRow old = reportDao.selectRequest(memberId, key);
            if (!old.getBodyHash().equals(hash)) {
                throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "REQUEST_KEY_REUSED",
                        "같은 요청 키로 다른 내용을 보냈어요. 다시 시도해 주세요.");
            }
            if ("COMPLETED".equals(old.getStatus())) {
                return getReport(memberId, old.getReportId());      // AI를 다시 부르지 않음
            }
            if (reportDao.restartRequest(memberId, key) == 0) {
                throw new ApiException(HttpStatus.CONFLICT, "REQUEST_IN_PROGRESS",
                        "리포트를 만들고 있어요. 잠시 후 내 리포트에서 확인해 주세요.");
            }
        }

        // 2. 차감하고 만들기. 저장까지 실패하면 환불. 키 완료 처리는 저장과 한 트랜잭션 (ReportSaver)
        //    잔액이 부족해도 요청 키가 풀리도록 차감도 try 안에서
        Long id;
        try {
            id = credits.use(memberId, CreditFeature.REPORT, key, () -> generate(memberId, key, request));
        } catch (RuntimeException e) {
            reportDao.failRequest(memberId, key);       // 같은 키로 다시 시도할 수 있게
            throw e;
        }
        return getReport(memberId, id);
    }

    // AI에 물어보고 저장한 뒤 리포트 id를 돌려줌
    private Long generate(Long memberId, String requestKey, ReportCreateRequest request) {
        if (request.image() != null) {
            PhotoCheck.check(request.image()); // 돈이 드는 AI를 부르기 전에 확인
        }
        Map<String, BigDecimal> edits = toMap(request.edits());
        Budget budget = request.budget() == null ? Budget.EFFECT : request.budget();

        // 1. 얼굴형, 지금 분위기, 추구미를 AI에 동시에 물어봄. 다른 스레드에서도 내 GMS 키를 쓰도록 carry로 넘김
        CompletableFuture<AiFaceShape.Shape> shapeCall = CompletableFuture.supplyAsync(() -> faceShape(request));
        CompletableFuture<String> nowMoodCall = CompletableFuture.supplyAsync(CurrentGmsKey.carry(() -> nowMood(request)));
        CompletableFuture<AiMood> pursuitCall = CompletableFuture.supplyAsync(
                CurrentGmsKey.carry(() -> aiEngineClient.pursuitMood(edits, null)));
        AiFaceShape.Shape shape = join(shapeCall);
        String nowMood = join(nowMoodCall);
        AiMood pursuit = join(pursuitCall);

        // 2. 추천 시술과 이유, 요약
        AiReport ai = aiEngineClient.report(edits, request.areas(), budget.name().toLowerCase(),
                pursuit.types(), shape == null ? null : shape.shape());

        // 3. 저장
        Report report = new Report();
        report.setMemberId(memberId);
        report.setTitle(isBlank(request.title()) ? "나의 디자인" : request.title().strip());
        report.setBudget(budget.name());
        report.setMemo(request.memo());
        report.setFaceShape(shapeText(shape));
        report.setNowMood(nowMood);
        report.setPursuitTypes(String.join(",", pursuit.types()));
        report.setPursuitLine(pursuit.line());
        report.setSummary(ai.summary());
        return reportSaver.save(report, request.edits(), toReportProcedures(ai, procedureIds()), requestKey);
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
        ReportDetailResponse.Pursuit pursuit = new ReportDetailResponse.Pursuit(split(report.getPursuitTypes()),
                report.getPursuitLine(), Math.max(0, PURSUIT_RETRY_LIMIT - report.getPursuitRetry()));

        return new ReportDetailResponse(report.getId(), report.getTitle(), report.getBudget(), report.getMemo(),
                report.getCreatedAt(), report.getUpdatedAt(), report.getFaceShape(), report.getNowMood(),
                pursuit, report.getSummary(), edits,
                toRecommendations(reportDao.selectProcedures(reportId)),
                reportDao.selectQuestions(reportId), NOTICE);
    }

    @Override
    public ReportDetailResponse update(Long memberId, Long reportId, ReportUpdateRequest request) {
        findMine(memberId, reportId);
        reportDao.updateReport(reportId, memberId, request.title(), request.memo());
        return getReport(memberId, reportId);
    }

    @Override
    public ReportDetailResponse updatePursuit(Long memberId, Long reportId, PursuitRequest request) {
        Report report = findMine(memberId, reportId);
        List<String> now = split(report.getPursuitTypes());
        List<String> types = request.types() == null ? now : request.types();

        if (!isBlank(request.line())) {
            report.setPursuitLine(request.line().strip());      // 직접 쓴 문장은 AI를 부르지 않음
        } else {
            if (types.isEmpty()) {
                throw new BadRequestException("분위기를 골라주세요");
            }
            boolean counted = new HashSet<>(types).equals(new HashSet<>(now));      // 같은 분위기로 다른 문장 보기
            if (counted) {
                // 검사와 +1을 한 문장으로 해서 동시에 와도 3번만 통과. AI 비용이 들기 전에 막음
                if (reportDao.increasePursuitRetry(reportId, memberId, PURSUIT_RETRY_LIMIT) == 0) {
                    throw new BadRequestException("다른 문장은 " + PURSUIT_RETRY_LIMIT + "번까지 볼 수 있어요. 직접 수정해보세요.");
                }
            }
            try {
                Map<String, BigDecimal> edits = new LinkedHashMap<>();
                reportDao.selectEdits(reportId).forEach(e -> edits.put(e.getFilterCode(), e.getStrength()));
                // AI가 준비된 문장으로 답했으면 환불
                report.setPursuitLine(credits.use(memberId, CreditFeature.PURSUIT, null,
                        () -> aiEngineClient.pursuitMood(edits, types),
                        mood -> "fallback".equals(mood.source())).line());
            } catch (RuntimeException e) {
                if (counted) {
                    reportDao.decreasePursuitRetry(reportId);       // 문장을 못 받았으면 횟수를 돌려줌 (크레딧은 credits.use가 환불)
                }
                throw e;
            }
        }
        report.setPursuitTypes(String.join(",", types));
        reportDao.updatePursuit(report);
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

    /* ---------- AI ---------- */

    private AiFaceShape.Shape faceShape(ReportCreateRequest request) {
        if (request.image() == null || request.landmarks() == null) {
            return null;
        }
        AiFaceShape face = aiEngineClient.faceShape(request.image(), request.landmarks());
        return face.frontal() ? face.faceShape() : null;    // 고개가 돌아간 사진은 정확하지 않아서 뺌
    }

    // 동의했을 때만 사진을 보냄. 선택 항목이라 실패하면 비워 두고 리포트는 계속 만듦 (AI가 준비된 문장을 준 경우도 비움)
    private String nowMood(ReportCreateRequest request) {
        if (!Boolean.TRUE.equals(request.moodConsent()) || request.image() == null) {
            return null;
        }
        try {
            AiMood mood = aiEngineClient.nowMood(request.image());
            return "llm".equals(mood.source()) ? mood.line() : null;
        } catch (AiEngineException e) {
            log.warn("지금 분위기 실패, 비워 두고 저장: {}", e.getMessage());
            return null;
        }
    }

    // 비동기 호출에서 난 예외를 원래 예외로 다시 던짐 (GlobalExceptionHandler가 처리하도록)
    private static <T> T join(CompletableFuture<T> call) {
        try {
            return call.join();
        } catch (CompletionException e) {
            throw e.getCause() instanceof RuntimeException cause ? cause : e;
        }
    }

    /* ---------- 변환 ---------- */

    private static Map<String, BigDecimal> toMap(List<EditItem> items) {
        Map<String, BigDecimal> edits = new LinkedHashMap<>();
        for (EditItem item : items) {
            if (edits.put(item.filterCode(), item.strength()) != null) {
                throw new BadRequestException("같은 필터가 두 번 들어왔습니다: " + item.filterCode());
            }
        }
        return edits;
    }

    // AI는 시술 이름으로 답하므로 DB의 id를 찾을 표
    private Map<String, Long> procedureIds() {
        return catalogDao.selectProcedures().stream()
                .collect(Collectors.toMap(ProcedureRow::getName, ProcedureRow::getId));
    }

    // AI 추천 → 저장용 행 (대표는 rankNo 순서, 대안은 alternativeOf에 대표 시술 id). DB에 없는 이름은 뺌
    static List<ReportProcedure> toReportProcedures(AiReport ai, Map<String, Long> ids) {
        List<ReportProcedure> rows = new ArrayList<>();
        int rank = 1;
        for (AiReport.Item item : ai.recommendations()) {
            Long mainId = ids.get(item.procedure());
            if (mainId == null) {
                continue;
            }
            String filters = item.because().stream().map(AiReport.Because::filter).collect(Collectors.joining(","));
            rows.add(new ReportProcedure(mainId, item.score(), rank++, null, filters, item.level(),
                    ai.reasons().get(item.procedure()), item.cost().text(), item.cost().basis()));
            int altRank = 1;
            for (AiReport.Alternative alt : item.alternatives()) {
                if (ids.containsKey(alt.procedure())) {
                    rows.add(new ReportProcedure(ids.get(alt.procedure()), alt.score(), altRank++, mainId,
                            null, null, null, null, null));
                }
            }
        }
        return rows;
    }

    // 저장된 행 → 응답 (대표 아래에 대안 이름을 붙임)
    static List<ReportDetailResponse.Recommendation> toRecommendations(List<ReportProcedureRow> rows) {
        Map<Long, List<String>> altsByMain = new HashMap<>();
        for (ReportProcedureRow row : rows) {
            if (row.getAlternativeOf() != null) {
                altsByMain.computeIfAbsent(row.getAlternativeOf(), k -> new ArrayList<>()).add(row.getName());
            }
        }
        return rows.stream()
                .filter(row -> row.getAlternativeOf() == null)
                .sorted(Comparator.comparingInt(ReportProcedureRow::getRankNo))
                .map(row -> new ReportDetailResponse.Recommendation(row.getProcedureId(), row.getName(), row.getCategory(),
                        row.getLevel(), row.getScore(), row.getReason(), split(row.getReasonFilters()),
                        costText(row), row.getCostBasis(), row.getDurationText(), row.getDowntimeText(),
                        altsByMain.getOrDefault(row.getProcedureId(), List.of())))
                .toList();
    }

    // 예전에 만든 리포트는 costText가 없어서 DB 가격 범위를 씀
    private static String costText(ReportProcedureRow row) {
        if (row.getCostText() != null || row.getPriceMin() == null) {
            return row.getCostText();
        }
        return row.getPriceMin().equals(row.getPriceMax())
                ? row.getPriceMin() + "만원"
                : row.getPriceMin() + "~" + row.getPriceMax() + "만원";
    }

    // "달걀형 (하트형과 중간)"
    private static String shapeText(AiFaceShape.Shape shape) {
        if (shape == null) {
            return null;
        }
        return shape.mixedWith() == null ? shape.shape() : shape.shape() + " (" + shape.mixedWith() + "과 중간)";
    }

    private static List<String> split(String joined) {
        return isBlank(joined) ? List.of() : List.of(joined.split(","));
    }

    // 요청 본문 요약. record라서 toString()에 모든 값이 들어감
    private static String hash(ReportCreateRequest request) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(request.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}
