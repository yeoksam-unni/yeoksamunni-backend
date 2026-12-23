package com.yeoksamunni.mail;

import com.yeoksamunni.auth.dto.EmailPurpose;
import com.yeoksamunni.auth.service.AuthMailSender;
import com.yeoksamunni.support.FakeSmtp;
import com.yeoksamunni.support.FakeSmtp.Mode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mock.env.MockEnvironment;

import java.io.IOException;
import java.net.ServerSocket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// 기본 계정 → 예비 계정. 메일 서버는 FakeSmtp
class MailGatewayUnitTest {

    private static final String MAIN = "main@test.com";
    private static final String SPARE = "spare@test.com";

    private final FakeSmtp smtp = new FakeSmtp();

    @AfterEach
    void close() {
        smtp.close();
    }

    private static JavaMailSenderImpl account(int port, String username) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost("localhost");
        sender.setPort(port);
        sender.setUsername(username);
        sender.setPassword("pw");
        sender.getJavaMailProperties().put("mail.smtp.auth", "true");
        sender.getJavaMailProperties().put("mail.smtp.timeout", "3000");
        return sender;
    }

    private MailGateway gateway(String spare) {
        return new MailGateway(account(smtp.port(), MAIN), spare, spare.isEmpty() ? "" : "pw");
    }

    private static MailAccount send(MailGateway gateway) {
        return gateway.send("to@test.com", "제목", "내용", null);
    }

    @Test
    void 평소에는_몇_번을_보내도_기본_계정만_쓴다() {
        MailGateway gateway = gateway(SPARE);
        for (int i = 0; i < 3; i++) {
            assertThat(send(gateway)).isEqualTo(MailAccount.PRIMARY);
        }
        assertThat(smtp.logins).containsOnly(MAIN).hasSize(3);
    }

    @ParameterizedTest
    @EnumSource(names = {"AUTH_FAIL", "LIMIT", "DROP", "DROP_SENDING"})
    void 기본_계정이_실패하면_예비_계정으로_한_번_보낸다(Mode mode) {
        smtp.mode(MAIN, mode);
        assertThat(send(gateway(SPARE))).isEqualTo(MailAccount.BACKUP);
        assertThat(smtp.logins).containsExactly(MAIN, SPARE);
        assertThat(smtp.mails).hasSize(1);
        assertThat(smtp.mails.getFirst().account()).isEqualTo(SPARE);
        assertThat(smtp.mails.getFirst().raw()).contains("From: " + SPARE);
    }

    @Test
    void 받는_주소가_잘못됐으면_예비_계정을_쓰지_않는다() {
        smtp.mode(MAIN, Mode.BAD_ADDRESS);
        assertThatThrownBy(() -> send(gateway(SPARE))).isInstanceOf(MailException.class);
        assertThat(smtp.logins).containsExactly(MAIN);
    }

    @Test
    void 둘_다_실패하면_실패를_알린다() {
        smtp.mode(MAIN, Mode.AUTH_FAIL);
        smtp.mode(SPARE, Mode.LIMIT);
        assertThatThrownBy(() -> send(gateway(SPARE))).isInstanceOf(MailException.class);
        assertThat(smtp.mails).isEmpty();
    }

    @Test
    void 예비_계정이_없으면_기본_계정만_쓴다() {
        MailGateway gateway = gateway("");
        assertThat(send(gateway)).isEqualTo(MailAccount.PRIMARY);
        smtp.mode(MAIN, Mode.AUTH_FAIL);
        assertThatThrownBy(() -> send(gateway)).isInstanceOf(MailException.class);
        assertThat(smtp.logins).containsOnly(MAIN);
    }

    @Test
    void 메일_서버에_접속할_수_없는_것은_계정_문제로_본다() throws IOException {
        int closed;
        try (ServerSocket socket = new ServerSocket(0)) {
            closed = socket.getLocalPort();
        }
        assertThatThrownBy(() -> account(closed, MAIN).send(account(closed, MAIN).createMimeMessage()))
                .isInstanceOfSatisfying(MailException.class, e -> assertThat(MailFailure.isAccountProblem(e)).isTrue());
    }

    @Test
    void 인증번호_메일과_연결_확인도_예비_계정으로_넘어간다() {
        smtp.mode(MAIN, Mode.AUTH_FAIL);
        AuthMailSender auth = new AuthMailSender(gateway(SPARE), new MockEnvironment());
        auth.sendCode("to@test.com", EmailPurpose.SIGNUP, "123456");
        assertThat(smtp.mails).extracting(FakeSmtp.Mail::account).containsExactly(SPARE);

        auth.checkConnection();
        assertThat(smtp.mails).hasSize(1);
        assertThat(smtp.logins).containsExactly(MAIN, SPARE, MAIN, SPARE);
    }
}
