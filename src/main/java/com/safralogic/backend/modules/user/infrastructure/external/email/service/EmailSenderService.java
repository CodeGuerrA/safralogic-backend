package com.safralogic.backend.modules.user.infrastructure.external.email.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Recover;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.infrastructure.external.email.config.EmailSenderProperties;
import com.safralogic.backend.modules.user.infrastructure.external.email.exception.EmailSendException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Servico de envio de email com retry automatico via Spring Retry.
 *
 * <p>Usa {@link JavaMailSender} para enviar emails HTML via SMTP.
 * Em caso de falha ({@link MailException} ou {@link MessagingException}),
 * tenta novamente ate 3 vezes com backoff exponencial (2s, 4s, 8s).</p>
 *
 * <p>Se todas as tentativas falharem, o metodo {@link #recoverFromMailException}
 * e invocado como fallback, lancando {@link EmailSendException}.</p>
 *
 * <p>O endereco remetente (from) vem do {@link EmailSenderProperties}.</p>
 *
 * @see EmailRetryConfig
 * @see EmailSendException
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailSenderService {

    private static final int MAX_RETRY_ATTEMPTS = 3;
    private static final long RETRY_DELAY_MS = 2000;
    private static final double RETRY_MULTIPLIER = 2.0;

    private final JavaMailSender javaMailSender;
    private final EmailSenderProperties emailSenderProperties;

    /**
     * Envia um email HTML com retry automatico em caso de falha SMTP.
     *
     * @param to          endereco de email do destinatario
     * @param subject     assunto do email
     * @param htmlContent conteudo HTML renderizado do email
     * @throws EmailSendException se ocorrer erro inesperado (sem retry)
     * @throws MailException      se falha SMTP (com retry automatico)
     */
    @Retryable(retryFor = { MailException.class, MessagingException.class }, noRetryFor = {
            EmailSendException.class }, maxAttempts = MAX_RETRY_ATTEMPTS, backoff = @Backoff(delay = RETRY_DELAY_MS, multiplier = RETRY_MULTIPLIER))
    public void send(String to, String subject, String htmlContent) {
        try {
            log.debug("Tentando enviar email para: {}", to);
            MimeMessage message = createMimeMessage(to, subject, htmlContent);
            javaMailSender.send(message);
            log.info("Email enviado com sucesso");

        } catch (MailException e) {
            log.warn("Falha ao enviar email (sera feito retry): {}", e.getMessage());
            throw e;
        } catch (MessagingException e) {
            log.warn("Erro de mensagem ao enviar email (sera feito retry): {}", e.getMessage());
            throw new MailException("Erro ao criar mensagem de email", e) {
            };
        } catch (Exception e) {
            log.error("Erro inesperado ao enviar email", e);
            throw new EmailSendException(
                    "Falha ao enviar email: " + e.getMessage(),
                    to,
                    e);
        }
    }

    /**
     * Envia e-mail multipart/alternative (texto puro e HTML) com um anexo e, se houver, Reply-To. O From
     * continua o remetente do sistema: usar o e-mail de quem escreve como From falharia no SPF/DMARC.
     *
     * @param replyTo e-mail para a resposta (pode ser nulo)
     * @param replyToName nome exibido no Reply-To (pode ser nulo)
     */
    @Retryable(retryFor = { MailException.class, MessagingException.class }, noRetryFor = {
            EmailSendException.class }, maxAttempts = MAX_RETRY_ATTEMPTS, backoff = @Backoff(delay = RETRY_DELAY_MS, multiplier = RETRY_MULTIPLIER))
    public void sendWithAttachment(String to, String replyTo, String replyToName, String subject, String htmlContent,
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
            log.info("Email com anexo enviado com sucesso");
        } catch (MailException e) {
            log.warn("Falha ao enviar email com anexo (sera feito retry): {}", e.getMessage());
            throw e;
        } catch (MessagingException e) {
            throw new MailException("Erro ao criar mensagem de email", e) {
            };
        } catch (Exception e) {
            log.error("Erro inesperado ao enviar email com anexo", e);
            throw new EmailSendException("Falha ao enviar email: " + e.getMessage(), to, e);
        }
    }

    @Recover
    public void recoverFromMailException(MailException e, String to, String replyTo, String replyToName,
            String subject, String htmlContent, String textContent, String attachmentName, byte[] attachment) {
        log.error("Falha definitiva ao enviar email com anexo apos {} tentativas", MAX_RETRY_ATTEMPTS, e);
        throw new EmailSendException(
                "Falha ao enviar email apos " + MAX_RETRY_ATTEMPTS + " tentativas: " + e.getMessage(), to, e);
    }

    /**
     * Metodo de recuperacao invocado apos esgotar todas as tentativas de retry.
     * Lanca {@link EmailSendException} com a causa original.
     *
     * @param e           excecao da ultima tentativa de envio
     * @param to          endereco de email do destinatario
     * @param subject     assunto do email
     * @param htmlContent conteudo HTML do email
     * @throws EmailSendException sempre - indica falha definitiva
     */
    @Recover
    public void recoverFromMailException(MailException e, String to, String subject, String htmlContent) {
        log.error("Falha definitiva ao enviar email apos {} tentativas", MAX_RETRY_ATTEMPTS, e);
        throw new EmailSendException(
                "Falha ao enviar email apos " + MAX_RETRY_ATTEMPTS + " tentativas: " + e.getMessage(),
                to,
                e);
    }

    /**
     * Cria o MimeMessage configurado com remetente, destinatario, assunto e conteudo HTML.
     *
     * @param to          endereco de email do destinatario
     * @param subject     assunto do email
     * @param htmlContent conteudo HTML do email
     * @return mensagem MIME pronta para envio
     * @throws MessagingException se houver erro na construcao da mensagem
     */
    private MimeMessage createMimeMessage(String to, String subject, String htmlContent) throws MessagingException {
        MimeMessage message = javaMailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
        helper.setFrom(emailSenderProperties.username());
        helper.setTo(to);
        helper.setSubject(subject);
        helper.setText(htmlContent, true);
        return message;
    }
}
