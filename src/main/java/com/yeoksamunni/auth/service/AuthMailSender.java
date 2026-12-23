package com.yeoksamunni.auth.service;

import com.yeoksamunni.auth.dto.EmailPurpose;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

// 메일 발송. 요청을 잡아두지 않게 다른 스레드에서 보냄 (실패는 화면의 '다시 보내기'로 해결)
@Slf4j
@Component
public class AuthMailSender {

    private final JavaMailSender mailSender;
    private final String from;
    private final boolean local;

    public AuthMailSender(JavaMailSender mailSender, @Value("${spring.mail.username}") String from,
                          Environment environment) {
        this.mailSender = mailSender;
        this.from = from;
        this.local = environment.acceptsProfiles(Profiles.of("local"));
    }

    // Gmail 설정이 없으면 보낼 수 없음. local 프로필에서는 메일 대신 로그에 남김
    public boolean available() {
        return !from.isBlank() || local;
    }

    @Async("applicationTaskExecutor")
    public void sendCode(String email, EmailPurpose purpose, String code) {
        String action = purpose == EmailPurpose.SIGNUP ? "회원가입" : "비밀번호 재설정";
        send(email, "[역삼언니] 인증번호 " + code, """
                역삼언니 %s 인증번호는 %s 입니다.
                10분 안에 앱으로 돌아가 입력해주세요.

                직접 요청하지 않았다면 이 메일을 무시하세요. 인증번호를 다른 사람에게 알려주지 마세요.
                """.formatted(action, code));
    }

    // 이미 가입된 메일로 가입을 시도했을 때. 화면이 아니라 메일 주인에게만 알림
    @Async("applicationTaskExecutor")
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
        try {
            mailSender.send(message);
        } catch (MailException e) {
            // 예외 메시지에는 메일 주소가 들어갈 수 있어 종류만 남김
            log.warn("메일 발송 실패: {}", e.getClass().getSimpleName());
        }
    }
}
