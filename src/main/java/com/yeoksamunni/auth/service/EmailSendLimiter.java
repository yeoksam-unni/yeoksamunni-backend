package com.yeoksamunni.auth.service;

import com.yeoksamunni.auth.dao.EmailAuthDao;
import com.yeoksamunni.common.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// 메일 발송 한도. 가입된 메일이든 아니든 똑같이 셈
@Component
@RequiredArgsConstructor
public class EmailSendLimiter {

    private static final String ALL = "*"; // 서비스 전체를 세는 줄

    private final EmailAuthDao emailAuthDao;

    @Value("${yeoksam.email.cooldown-seconds}")
    private int cooldownSeconds;
    @Value("${yeoksam.email.daily-per-email}")
    private int dailyPerEmail;
    @Value("${yeoksam.email.daily-total}")
    private int dailyTotal;

    // 전체 한도에서 막히면 메일별 횟수도 되돌림 (트랜잭션 롤백)
    @Transactional
    public void take(String email) {
        emailAuthDao.createLimitRow(email);
        if (emailAuthDao.takeSend(email, dailyPerEmail, cooldownSeconds) == 0) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "EMAIL_LIMIT",
                    "인증번호는 1분에 한 번, 하루 " + dailyPerEmail + "번까지 받을 수 있어요");
        }
        takeTotal();
    }

    // 리포트 메일. 인증번호 횟수를 쓰지 않게 줄을 따로 두고, 주소 대신 해시로 셈.
    // 게스트가 아무 주소나 넣을 수 있어서 받는 주소마다 하루 횟수를 제한
    @Transactional
    public void takeReport(String emailHash) {
        String row = "report:" + emailHash;
        emailAuthDao.createLimitRow(row);
        if (emailAuthDao.takeSend(row, dailyPerEmail, 0) == 0) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "EMAIL_LIMIT",
                    "같은 주소로는 하루 " + dailyPerEmail + "번까지 보낼 수 있어요");
        }
        takeTotal();
    }

    private void takeTotal() {
        emailAuthDao.createLimitRow(ALL);
        if (emailAuthDao.takeSend(ALL, dailyTotal, 0) == 0) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "MAIL_UNAVAILABLE",
                    "오늘은 메일을 더 보낼 수 없어요. 내일 다시 시도해주세요");
        }
    }
}
