package com.safralogic.backend.shared.infrastructure.email.service;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import com.safralogic.backend.shared.infrastructure.email.config.EmailSenderProperties;
import com.safralogic.backend.shared.infrastructure.email.exception.EmailSendException;

import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * E-mail com anexo por SMTP. O From continua o remetente do sistema: usar o e-mail de quem escreve como From
 * falharia no SPF/DMARC; quem escreve vai no Reply-To.
 *
 * <p>Sem {@code @Retryable} de propósito: o envio é síncrono, e uma segunda tentativa depois de um tempo
 * esgotado pode entregar o mesmo e-mail duas vezes. Os tempos de espera do SMTP estão no
 * {@code application.properties}. No log vão só o código e a classe da exceção, nunca o endereço.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SmtpAttachmentMailAdapter {

    private final JavaMailSender javaMailSender;
    private final EmailSenderProperties emailSenderProperties;

    /**
     * Envia um e-mail multipart/alternative (texto puro e HTML) com um anexo PDF.
     *
     * @param replyTo     e-mail para a resposta (pode ser nulo)
     * @param replyToName nome exibido no Reply-To (pode ser nulo)
     */
    public void send(String to, String replyTo, String replyToName, String subject, String htmlContent,
            String textContent, String attachmentName, byte[] attachment) {
        try {
            MimeMessage message = javaMailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(emailSenderProperties.username());
            helper.setTo(to);
            if (replyTo != null && !replyTo.isBlank()) {
                helper.setReplyTo(replyTo, replyToName);
            }
            helper.setSubject(subject);
            helper.setText(textContent, htmlContent);
            helper.addAttachment(attachmentName, new ByteArrayResource(attachment), "application/pdf");
            javaMailSender.send(message);
            log.info("E-mail com anexo enviado");
        } catch (MailException e) {
            log.warn("Falha do SMTP ao enviar e-mail com anexo: {}", e.getClass().getSimpleName());
            throw new EmailSendException("Falha ao enviar e-mail: " + e.getClass().getSimpleName(), null, e);
        } catch (Exception e) {
            log.error("Erro inesperado ao montar o e-mail com anexo: {}", e.getClass().getSimpleName());
            throw new EmailSendException("Falha ao enviar e-mail: " + e.getClass().getSimpleName(), null, e);
        }
    }
}
