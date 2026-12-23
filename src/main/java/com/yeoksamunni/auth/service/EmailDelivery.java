package com.yeoksamunni.auth.service;

import com.yeoksamunni.auth.dao.EmailAuthDao;
import com.yeoksamunni.auth.dto.EmailPurpose;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

// 요청을 잡아두지 않게 다른 스레드에서 메일을 보내고 결과를 기록함. 자동으로 다시 보내지는 않음
@Slf4j
@Component
@RequiredArgsConstructor
public class EmailDelivery {

    private final AuthMailSender mailSender;
    private final EmailAuthDao emailAuthDao;

    @Async("applicationTaskExecutor")
    public void deliver(Long id, String email, EmailPurpose purpose, String code, boolean joined) {
        try {
            if (joined == (purpose == EmailPurpose.PASSWORD_RESET)) {
                mailSender.sendCode(email, purpose, code);
            } else if (joined) {
                mailSender.sendAlreadyJoined(email);
            } else {
                // 가입하지 않은 메일의 비밀번호 찾기: 보내지는 않지만 메일 서버에는 똑같이 접속해 봄.
                // 건너뛰면 메일 서버에 문제가 있을 때 가입된 메일만 FAILED가 되어 가입 여부가 드러남
                mailSender.checkConnection();
            }
        } catch (RuntimeException e) {
            // 예외 메시지에는 메일 주소가 들어갈 수 있어 종류만 남김
            log.warn("메일 발송 실패: {}", e.getClass().getSimpleName());
            failed(id, email);
            return;
        }
        emailAuthDao.markSent(id);
    }

    // 실패하면 화면에서 바로 다시 보낼 수 있게 1분 제한을 풂
    void failed(Long id, String email) {
        emailAuthDao.releaseCooldown(email);
        emailAuthDao.markFailed(id);
    }
}
