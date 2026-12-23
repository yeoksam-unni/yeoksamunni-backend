package com.yeoksamunni.auth;

import com.yeoksamunni.auth.dto.EmailPurpose;
import com.yeoksamunni.auth.service.AuthMailSender;
import com.yeoksamunni.mail.MailGateway;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthMailSenderUnitTest {

    private final JavaMailSenderImpl smtp = mock(JavaMailSenderImpl.class);
    private final AuthMailSender sender = new AuthMailSender(new MailGateway(smtp, "", ""), new MockEnvironment());

    @BeforeEach
    void account() {
        when(smtp.getUsername()).thenReturn("me@test.com");
        when(smtp.createMimeMessage()).thenReturn(new MimeMessage((Session) null));
    }

    @Test
    void 발송_실패를_숨기지_않고_알린다() {
        doThrow(new MailSendException("실패")).when(smtp).send(any(MimeMessage.class));
        assertThatThrownBy(() -> sender.sendCode("a@test.com", EmailPurpose.SIGNUP, "123456")).isInstanceOf(MailException.class);
    }

    @Test
    void 연결_확인은_메일을_보내지_않고_실패만_알린다() throws MessagingException {
        sender.checkConnection();
        doThrow(new MessagingException("실패")).when(smtp).testConnection();
        assertThatThrownBy(sender::checkConnection).isInstanceOf(MailException.class);
        verify(smtp, never()).send(any(MimeMessage.class));
    }
}
