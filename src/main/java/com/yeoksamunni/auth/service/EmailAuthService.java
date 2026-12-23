package com.yeoksamunni.auth.service;

import com.yeoksamunni.auth.dao.EmailAuthDao;
import com.yeoksamunni.auth.dto.EmailPurpose;
import com.yeoksamunni.auth.dto.EmailVerification;
import com.yeoksamunni.auth.dto.SendStatus;
import com.yeoksamunni.auth.dto.VerifiedEmail;
import com.yeoksamunni.common.exception.ApiException;
import com.yeoksamunni.member.dao.MemberDao;
import lombok.RequiredArgsConstructor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class EmailAuthService {

    private static final int MAX_ATTEMPTS = 5;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final EmailAuthDao emailAuthDao;
    private final MemberDao memberDao;
    private final EmailSendLimiter sendLimiter;
    private final AuthMailSender mailSender;
    private final EmailDelivery delivery;
    private final PasswordEncoder passwordEncoder;

    // 가입된 메일인지에 따라 달라지는 것은 메일 내용뿐. 응답, 한도, 저장하는 줄은 모두 같음
    // 돌려주는 요청 ID는 세션에 넣고 발송 상태를 확인할 때 씀
    public Long send(String rawEmail, EmailPurpose purpose) {
        if (!mailSender.available()) {
            throw unavailable();
        }
        String email = normalize(rawEmail);
        sendLimiter.take(email);

        String code = "%06d".formatted(RANDOM.nextInt(1_000_000));
        EmailVerification verification = new EmailVerification();
        verification.setEmail(email);
        verification.setPurpose(purpose);
        verification.setCodeHash(passwordEncoder.encode(code));
        emailAuthDao.insertCode(verification);

        boolean joined = memberDao.countByEmail(email) > 0;
        try {
            delivery.deliver(verification.getId(), email, purpose, code, joined);
        } catch (TaskRejectedException e) { // 보낼 메일이 너무 많이 밀림
            delivery.failed(verification.getId(), email);
            throw unavailable();
        }
        return verification.getId();
    }

    // requestId가 없거나 지난 기록이 지워졌으면 NONE
    public SendStatus status(Long requestId) {
        SendStatus status = requestId == null ? null : emailAuthDao.selectSendStatus(requestId);
        return status == null ? SendStatus.NONE : status;
    }

    // 트랜잭션으로 묶지 않음: 틀렸을 때 예외가 나도 틀린 횟수는 남아야 함
    public VerifiedEmail verify(String rawEmail, EmailPurpose purpose, String code) {
        String email = normalize(rawEmail);
        EmailVerification latest = emailAuthDao.selectLatest(email, purpose);
        if (latest == null || latest.isExpired()) {
            throw invalid("CODE_EXPIRED", "인증 시간이 지났어요. 인증번호를 다시 받아주세요");
        }
        // 코드를 비교하기 전에 횟수부터 올려서, 동시에 여러 번 보내도 5번까지만 비교함
        if (emailAuthDao.addAttempt(latest.getId(), MAX_ATTEMPTS) == 0) {
            throw invalid("CODE_DISCARDED", "더 쓸 수 없는 인증번호예요. 인증번호를 다시 받아주세요");
        }
        if (!passwordEncoder.matches(code, latest.getCodeHash())) {
            throw invalid("CODE_MISMATCH", "인증번호가 맞지 않아요. " + MAX_ATTEMPTS + "번 틀리면 다시 받아야 해요");
        }
        if (emailAuthDao.markUsed(latest.getId()) == 0) {
            throw invalid("CODE_DISCARDED", "더 쓸 수 없는 인증번호예요. 인증번호를 다시 받아주세요");
        }
        return new VerifiedEmail(latest.getEmail(), purpose, System.currentTimeMillis());
    }

    // 하루 지난 인증 기록 정리
    @Scheduled(cron = "0 20 * * * *")
    public void deleteOld() {
        emailAuthDao.deleteOldCodes();
        emailAuthDao.deleteOldLimits();
    }

    public static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static ApiException invalid(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "MAIL_UNAVAILABLE",
                "지금은 메일을 보낼 수 없어요. 잠시 후 다시 시도해주세요");
    }
}
