package com.yeoksamunni.report.send;

import com.yeoksamunni.auth.service.EmailSendLimiter;
import com.yeoksamunni.common.exception.ApiException;
import com.yeoksamunni.report.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// 보내기 전에 한도를 확인하고 기록을 남김. 메일을 보내는 동안 DB를 잡지 않도록 발송과 나눔
@Component
@RequiredArgsConstructor
class ReportSendLog {

    private final ReportSendDao dao;
    private final ReportService reportService;
    private final EmailSendLimiter limiter;
    private final ReportSendProperties properties;

    // 새 요청이면 PENDING으로 저장하고 null, 이미 받은 요청 키면 그 기록을 돌려줌
    // 회원 줄을 잠가서, 동시에 와도 하나씩 확인함
    @Transactional
    public ReportSend start(ReportSend send, String emailHash, boolean guest) {
        dao.lockMember(send.getMemberId());
        ReportSend old = dao.selectByKey(send.getMemberId(), send.getRequestKey());
        if (old != null) {
            return old;
        }
        reportService.getReport(send.getMemberId(), send.getReportId());    // 내 리포트가 아니면 404
        if (dao.countRecent(send.getReportId(), properties.cooldownSeconds()) > 0) {
            throw limit("방금 보냈어요. 메일함을 확인하고, 안 왔으면 " + properties.cooldownSeconds() + "초 뒤에 다시 보내주세요");
        }
        int daily = guest ? properties.dailyPerGuest() : properties.dailyPerMember();
        if (dao.countToday(send.getMemberId()) >= daily) {
            throw limit("리포트 메일은 하루 " + daily + "번까지 보낼 수 있어요");
        }
        limiter.takeReport(emailHash);
        dao.insert(send);
        return null;
    }

    private static ApiException limit(String message) {
        return new ApiException(HttpStatus.TOO_MANY_REQUESTS, "REPORT_SEND_LIMIT", message);
    }
}
