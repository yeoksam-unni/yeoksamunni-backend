package com.yeoksamunni.auth.service;

import com.yeoksamunni.auth.dto.EmailPurpose;
import jakarta.mail.MessagingException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Component;

// 메일 내용을 만들고 보냄. 실패하면 MailException. 다른 스레드에서 부르는 일과 결과 기록은 EmailDelivery가 함
@Slf4j
@Component
public class AuthMailSender {

    private final JavaMailSenderImpl mailSender;
    private final String from;
    private final boolean local;

    public AuthMailSender(JavaMailSenderImpl mailSender, @Value("${spring.mail.username}") String from,
                          Environment environment) {
        this.mailSender = mailSender;
        this.from = from;
        this.local = environment.acceptsProfiles(Profiles.of("local"));
    }

    // Gmail 설정이 없으면 보낼 수 없음. local 프로필에서는 메일 대신 로그에 남김
    public boolean available() {
        return !from.isBlank() || local;
    }

    public void sendCode(String email, EmailPurpose purpose, String code) {
        String action = purpose == EmailPurpose.SIGNUP ? "회원가입" : "비밀번호 재설정";
        send(email, "[역삼언니] 인증번호 " + code, """
                역삼언니 %s 인증번호는 %s 입니다.
                10분 안에 앱으로 돌아가 입력해주세요.

                직접 요청하지 않았다면 이 메일을 무시하세요. 인증번호를 다른 사람에게 알려주지 마세요.
                """.formatted(action, code));
    }

    // 이미 가입된 메일로 가입을 시도했을 때. 화면이 아니라 메일 주인에게만 알림
    public void sendAlreadyJoined(String email) {
        send(email, "[역삼언니] 이미 가입된 이메일이에요", """
                이 이메일로 회원가입 요청이 있었는데, 이미 역삼언니에 가입되어 있어요.
                앱에서 로그인하거나, 비밀번호가 기억나지 않으면 비밀번호 찾기를 이용해주세요.

                직접 요청하지 않았다면 이 메일을 무시하세요.
                """);
    }

    private void send(String email, String subject, String text) {
        if (from.isBlank()) {
            log.info("[local] 메일 설정이 없어 로그로 대신함: {}", subject);
            return;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(email);
        message.setSubject(subject);
        message.setText(text);
        mailSender.send(message);
    }

    // 메일을 보내지 않고 접속과 로그인만 해 봄
    public void checkConnection() {
        if (from.isBlank()) {
            return;
        }
        try {
            mailSender.testConnection();
        } catch (MessagingException e) {
            throw new MailSendException("메일 서버 연결 실패", e);
        }
    }
}
