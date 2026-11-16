package com.safralogic.backend.modules.user.infrastructure.external.email.service;

import org.springframework.stereotype.Component;

import com.safralogic.backend.shared.infrastructure.email.exception.EmailTemplateException;
import com.safralogic.backend.shared.infrastructure.email.service.EmailSenderService;
import com.safralogic.backend.modules.user.infrastructure.external.email.strategy.EmailStrategy;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Orquestrador central do fluxo de envio de email.
 *
 * <p>Coordena o pipeline: {@link EmailStrategy} → {@link EmailTemplateProcessor} → {@link EmailSenderService}.</p>
 * <ol>
 *   <li>Obtem o assunto da estrategia ({@code strategy.getSubject()})</li>
 *   <li>Constroi o conteudo HTML via estrategia ({@code strategy.buildContent()})</li>
 *   <li>Delega o envio ao {@link EmailSenderService}</li>
 * </ol>
 *
 * <p>Se ocorrer erro no processamento do template, encapsula com o email do destinatario
 * e relanca como {@link EmailTemplateException}.</p>
 *
 * @see EmailStrategy
 * @see EmailSenderService
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EmailStrategyExecutor {

    private final EmailSenderService emailSenderService;

    /**
     * Executa o pipeline completo de envio de email usando a estrategia fornecida.
     *
     * @param to       endereco de email do destinatario
     * @param strategy estrategia que define assunto e conteudo do email
     * @param content  DTO com os dados para popular o template
     * @param <T>      tipo do DTO de conteudo
     * @throws EmailTemplateException se falhar ao construir o conteudo HTML
     * @throws EmailSendException     se falhar ao enviar o email via SMTP
     */
    public <T> void execute(String to, EmailStrategy<T> strategy, T content) {
        log.debug("Executando estrategia de email para: {}", to);
        String subject = strategy.getSubject();
        String htmlContent = buildContent(to, strategy, content);
        emailSenderService.send(to, subject, htmlContent);
    }

    private <T> String buildContent(String to, EmailStrategy<T> strategy, T content) {
        try {
            return strategy.buildContent(content);
        } catch (EmailTemplateException e) {
            log.error("Erro ao construir conteudo do email: {}", e.getMessage());
            throw new EmailTemplateException(e.getMessage(), to, e);
        }
    }
}
