package com.safralogic.backend.modules.user.infrastructure.external.email.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.javamail.JavaMailSender;

import com.safralogic.backend.modules.user.infrastructure.external.email.config.EmailSenderProperties;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;

/** A mensagem montada de verdade (sem SMTP): multipart/alternative, anexo PDF, Reply-To e From do sistema. */
class EmailSenderServiceAttachmentTest {

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final EmailSenderService service = new EmailSenderService(mailSender,
            new EmailSenderProperties("noreply@safralogic.com"));

    @Test
    void sendWithAttachment_buildsHtmlAndTextAlternatives_withThePdfAndReplyTo() throws Exception {
        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage(Session.getInstance(new Properties())));

        service.sendWithAttachment("joao@fazenda.com", "carlos@safralogic.com", "Carlos Técnico", "Assunto",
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
    void sendWithAttachment_withoutReplyTo_leavesReplyToUnset() throws Exception {
        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage(Session.getInstance(new Properties())));

        service.sendWithAttachment("joao@fazenda.com", null, null, "Assunto", "<p>html</p>", "texto",
                "relatorio.pdf", "%PDF".getBytes());

        ArgumentCaptor<MimeMessage> sent = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(sent.capture());
        assertThat(sent.getValue().getHeader("Reply-To")).isNull();
    }
}
