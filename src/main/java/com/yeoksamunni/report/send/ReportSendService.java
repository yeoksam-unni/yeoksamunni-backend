package com.yeoksamunni.report.send;

import com.yeoksamunni.auth.service.EmailAuthService;
import com.yeoksamunni.common.exception.ApiException;
import com.yeoksamunni.common.exception.BadRequestException;
import com.yeoksamunni.member.dao.MemberDao;
import com.yeoksamunni.member.dto.Member;
import com.yeoksamunni.report.dto.ReportDetailResponse;
import com.yeoksamunni.report.service.ReportService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

// 리포트 링크 보내기와 열기. 메일 주소 전체와 토큰은 로그에도 DB에도 남기지 않음
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportSendService {

    private static final int KEY_MAX = 64;      // report_send.request_key 길이
    private static final SecureRandom RANDOM = new SecureRandom();

    private final ReportSender sender;
    private final ReportSendLog sendLog;
    private final ReportSendDao dao;
    private final ReportService reportService;
    private final MemberDao memberDao;

    @Value("${yeoksam.app-url}")
    private String appUrl;

    // 메일이 나갈 때까지 기다렸다가 답함. 같은 요청 키로는 한 번만 보냄
    public ReportSendResponse send(Long memberId, Long reportId, String requestKey, String typedEmail) {
        if (requestKey == null || requestKey.isBlank() || requestKey.length() > KEY_MAX) {
            throw new BadRequestException("요청 키가 필요해요 (" + KEY_MAX + "자 이하)");
        }
        if (!sender.available()) {
            throw unavailable();
        }
        Member member = memberDao.selectById(memberId);
        String email = member.isGuest() ? typedEmail : member.getEmail();
        if (email == null || email.isBlank()) {
            throw new BadRequestException("이메일을 입력해주세요");
        }
        email = EmailAuthService.normalize(email);
        String token = newToken();

        ReportSend send = new ReportSend();
        send.setMemberId(memberId);
        send.setReportId(reportId);
        send.setRequestKey(requestKey);
        send.setChannel(sender.channel());
        send.setRecipient(mask(email));
        send.setTokenHash(sha256(token));
        ReportSend old = sendLog.start(send, sha256(email), member.isGuest());
        if (old != null) {
            return again(old, reportId);
        }

        String account;
        try {
            // 토큰은 # 뒤에 넣음: 브라우저가 서버로 보내지 않아서 접속 기록에 남지 않음
            account = sender.send(email, appUrl + "/#/r/" + token);
        } catch (RuntimeException e) {
            log.warn("리포트 발송 실패: {} ({})", send.getId(), e.getClass().getSimpleName()); // 예외 메시지에는 주소가 있을 수 있음
            dao.markFailed(send.getId());
            throw unavailable();
        }
        dao.markSent(send.getId(), account);
        return new ReportSendResponse(send.getRecipient());
    }

    // 이미 받은 요청 키. 다시 보내지 않고 그때 결과를 알려줌
    private static ReportSendResponse again(ReportSend old, Long reportId) {
        if (!old.getReportId().equals(reportId)) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "REQUEST_KEY_REUSED",
                    "같은 요청 키로 다른 리포트를 보냈어요. 다시 시도해 주세요.");
        }
        return switch (old.getStatus()) {
            case "SENT" -> new ReportSendResponse(old.getRecipient());
            case "PENDING" -> throw new ApiException(HttpStatus.CONFLICT, "REQUEST_IN_PROGRESS",
                    "메일을 보내고 있어요. 잠시 후 메일함을 확인해 주세요.");
            default -> throw unavailable();
        };
    }

    // 링크로 열기. 만료, 위조, 삭제된 리포트를 구분하지 않음
    public ReportDetailResponse open(String token) {
        ReportSend send = token == null ? null : dao.selectByToken(sha256(token));
        if (send == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "LINK_EXPIRED", "링크가 만료됐어요. 앱에서 다시 받아 주세요");
        }
        ReportDetailResponse r = reportService.getReport(send.getMemberId(), send.getReportId());
        // 메모는 본인만 보는 글이라 뺌
        return new ReportDetailResponse(r.id(), r.title(), r.budget(), null, r.createdAt(), r.updatedAt(),
                r.faceShape(), r.nowMood(), r.pursuit(), r.summary(), r.edits(), r.recommendations(), r.questions(), r.notice());
    }

    // 30일 지난 기록 정리
    @Scheduled(cron = "0 40 * * * *")
    public void deleteOld() {
        dao.deleteOld();
    }

    // abcd@gmail.com → a***@gmail.com
    static String mask(String email) {
        return email.charAt(0) + "***" + email.substring(email.lastIndexOf('@'));
    }

    // 256비트 임의 값
    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "MAIL_UNAVAILABLE",
                "지금은 메일을 보낼 수 없어요. 내 리포트에서 바로 확인해 주세요");
    }
}
