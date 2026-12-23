package com.yeoksamunni.mail;

import jakarta.mail.AuthenticationFailedException;
import jakarta.mail.MessagingException;
import org.eclipse.angus.mail.smtp.SMTPAddressFailedException;
import org.eclipse.angus.mail.smtp.SMTPSendFailedException;
import org.eclipse.angus.mail.smtp.SMTPSenderFailedException;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.MailSendException;

import java.io.IOException;
import java.util.Set;
import java.util.regex.Pattern;

// 다른 계정으로 보내면 될 만한 실패인지: 인증 실패, 한도 초과, 연결 오류.
// 받는 주소가 잘못된 것처럼 어느 계정으로 보내도 같은 실패는 아님
final class MailFailure {

    // 421 잠시 거절, 454·530·534·535 인증, -1 응답 없이 끊김
    private static final Set<Integer> ACCOUNT_CODES = Set.of(-1, 421, 454, 530, 534, 535);
    // Gmail: 5.4.5 하루 한도 초과, 4.7.x 너무 많이 보냄
    private static final Pattern LIMIT = Pattern.compile("\\b(5\\.4\\.5|4\\.7\\.\\d+)\\b");

    private MailFailure() {
    }

    static boolean isAccountProblem(MailException e) {
        if (e instanceof MailAuthenticationException) {
            return true;
        }
        if (!(e instanceof MailSendException send)) {
            return false;       // 메일을 만들다가 실패
        }
        if (send.getMessageExceptions().length == 0) {
            return true;        // 보내기 전, 접속하다가 실패
        }
        for (Exception cause : send.getMessageExceptions()) {
            if (isAccountProblem(cause)) {
                return true;
            }
        }
        return false;
    }

    // JavaMail은 원인을 getNextException으로 이어 둠
    private static boolean isAccountProblem(Exception e) {
        for (Exception now = e; now != null; now = now instanceof MessagingException m ? m.getNextException() : null) {
            if (now instanceof IOException || now instanceof AuthenticationFailedException) {
                return true;
            }
            Integer code = switch (now) {
                case SMTPSendFailedException x -> x.getReturnCode();
                case SMTPSenderFailedException x -> x.getReturnCode();
                case SMTPAddressFailedException x -> x.getReturnCode();
                default -> null;
            };
            if (code != null && (ACCOUNT_CODES.contains(code)
                    || now.getMessage() != null && LIMIT.matcher(now.getMessage()).find())) {
                return true;
            }
        }
        return false;
    }
}
