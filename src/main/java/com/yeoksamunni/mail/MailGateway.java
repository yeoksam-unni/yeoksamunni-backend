package com.yeoksamunni.mail;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

// 메일 발송. 항상 기본 계정으로 보내고, 계정이나 연결 문제로 실패했을 때만 예비 계정으로 한 번 더 보냄
@Slf4j
@Component
public class MailGateway {

    private final JavaMailSenderImpl primary;
    private final JavaMailSenderImpl backup;    // 설정하지 않았으면 null

    public MailGateway(JavaMailSenderImpl primary,
                       @Value("${yeoksam.mail.backup-username}") String backupUsername,
                       @Value("${yeoksam.mail.backup-password}") String backupPassword) {
        this.primary = primary;
        this.backup = backupUsername.isBlank() || backupPassword.isBlank() ? null
                : copy(primary, backupUsername, backupPassword);
    }

    public boolean available() {
        return primary.getUsername() != null && !primary.getUsername().isBlank();
    }

    // html이 null이면 글자만 보냄. 둘 다 실패하면 MailException
    public MailAccount send(String to, String subject, String text, String html) {
        return withBackup(sender -> sender.send(message(sender, to, subject, text, html)));
    }

    // 메일을 보내지 않고 접속과 로그인만 해 봄
    public void checkConnection() {
        withBackup(sender -> {
            try {
                sender.testConnection();
            } catch (MessagingException e) {
                throw new MailSendException("메일 서버 연결 실패", e);
            }
        });
    }

    private MailAccount withBackup(Action action) {
        try {
            action.run(primary);
            return MailAccount.PRIMARY;
        } catch (MailException e) {
            if (backup == null || !MailFailure.isAccountProblem(e)) {
                throw e;
            }
            // 예외 메시지에는 메일 주소가 들어갈 수 있어 종류만 남김
            log.warn("기본 메일 계정 실패({}), 예비 계정으로 다시 보냄", e.getClass().getSimpleName());
        }
        action.run(backup);
        return MailAccount.BACKUP;
    }

    private static MimeMessage message(JavaMailSenderImpl sender, String to, String subject, String text, String html) {
        MimeMessage message = sender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, html != null, StandardCharsets.UTF_8.name());
            helper.setFrom(sender.getUsername());
            helper.setTo(to);
            helper.setSubject(subject);
            if (html == null) {
                helper.setText(text);
            } else {
                helper.setText(text, html);
            }
        } catch (MessagingException e) {
            throw new MailPreparationException(e);
        }
        return message;
    }

    // 서버 주소와 제한 시간은 기본 계정과 같음
    private static JavaMailSenderImpl copy(JavaMailSenderImpl from, String username, String password) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(from.getHost());
        sender.setPort(from.getPort());
        sender.setProtocol(from.getProtocol());
        sender.setDefaultEncoding(from.getDefaultEncoding());
        sender.getJavaMailProperties().putAll(from.getJavaMailProperties());
        sender.setUsername(username);
        sender.setPassword(password);
        return sender;
    }

    private interface Action {
        void run(JavaMailSenderImpl sender);
    }
}
