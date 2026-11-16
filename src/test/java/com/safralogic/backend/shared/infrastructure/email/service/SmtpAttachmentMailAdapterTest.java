package com.safralogic.backend.shared.infrastructure.email.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import com.safralogic.backend.shared.infrastructure.email.config.EmailSenderProperties;
import com.safralogic.backend.shared.infrastructure.email.exception.EmailSendException;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;

/** A mensagem montada de verdade (sem SMTP): multipart/alternative, anexo PDF, Reply-To e From do sistema. */
class SmtpAttachmentMailAdapterTest {

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final SmtpAttachmentMailAdapter service = new SmtpAttachmentMailAdapter(mailSender,
            new EmailSenderProperties("noreply@safralogic.com"));

    @Test
    void send_buildsHtmlAndTextAlternatives_withThePdfAndReplyTo() throws Exception {
        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage(Session.getInstance(new Properties())));

        service.send("joao@fazenda.com", "carlos@safralogic.com", "Carlos Técnico", "Assunto",
                "<p>html</p>", "texto puro", "relatorio.pdf", "%PDF-1.7".getBytes());

        ArgumentCaptor<MimeMessage> sent = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(sent.capture());
        MimeMessage message = sent.getValue();
        message.saveChanges();
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        message.writeTo(raw);
        String mime = raw.toString("UTF-8");

        assertThat(message.getFrom()[0].toString()).isEqualTo("noreply@safralogic.com");
        assertThat(message.getReplyTo()[0].toString()).contains("carlos@safralogic.com");
        assertThat(message.getAllRecipients()).hasSize(1);
        assertThat(mime).contains("multipart/alternative", "text/plain", "text/html", "application/pdf",
                "filename=relatorio.pdf");
    }

    @Test
    void send_withoutReplyTo_leavesReplyToUnset() throws Exception {
        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage(Session.getInstance(new Properties())));

        service.send("joao@fazenda.com", null, null, "Assunto", "<p>html</p>", "texto",
                "relatorio.pdf", "%PDF".getBytes());

        ArgumentCaptor<MimeMessage> sent = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(sent.capture());
        assertThat(sent.getValue().getHeader("Reply-To")).isNull();
    }

    @Test
    void send_whenTheSmtpFails_isSentOnlyOnce_andTheLogDoesNotCarryTheAddress() {
        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage(Session.getInstance(new Properties())));
        doThrow(new MailSendException("falha com joao@fazenda.com")).when(mailSender).send(any(MimeMessage.class));

        assertThatThrownBy(() -> service.send("joao@fazenda.com", null, null, "Assunto", "<p>h</p>", "t",
                "relatorio.pdf", "%PDF".getBytes()))
                .isInstanceOf(EmailSendException.class)
                .satisfies(e -> assertThat(e.getMessage()).doesNotContain("joao@fazenda.com"));
        // Sem nova tentativa: repetir depois de um tempo esgotado poderia entregar o e-mail duas vezes.
        verify(mailSender, times(1)).send(any(MimeMessage.class));
    }
}
