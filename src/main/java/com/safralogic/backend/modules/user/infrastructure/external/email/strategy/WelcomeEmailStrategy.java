package com.safralogic.backend.modules.user.infrastructure.external.email.strategy;

import java.time.Year;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.infrastructure.external.email.dto.WelcomeEmailContent;
import com.safralogic.backend.modules.user.infrastructure.external.email.template.EmailTemplateProcessor;

import lombok.RequiredArgsConstructor;

/**
 * Estrategia para email de boas-vindas ao novo usuario.
 *
 * <p>Implementa {@link EmailStrategy} para montar o email enviado apos
 * a criacao do usuario, contendo a senha temporaria para primeiro acesso.</p>
 *
 * <p>Variaveis injetadas no template:</p>
 * <ul>
 *   <li>{@code username} - nome do usuario</li>
 *   <li>{@code temporaryPassword} - senha temporaria gerada</li>
 *   <li>{@code currentYear} - ano atual para o rodape</li>
 * </ul>
 *
 * <p>Template: {@code resources/templates/email/welcome-email.html}</p>
 *
 * @see WelcomeEmailContent
 * @see EmailTemplateProcessor
 */
@Component
@RequiredArgsConstructor
public class WelcomeEmailStrategy implements EmailStrategy<WelcomeEmailContent> {

    private static final String TEMPLATE_NAME = "welcome-email";
    private static final String SUBJECT = "Bem-vindo ao Best Whip Connect";

    private final EmailTemplateProcessor templateProcessor;

    /** {@inheritDoc} */
    @Override
    public String getSubject() {
        return SUBJECT;
    }

    /** {@inheritDoc} */
    @Override
    public String buildContent(WelcomeEmailContent dto) {
        Map<String, Object> variables = Map.of(
                "username", dto.username(),
                "temporaryPassword", dto.temporaryPassword(),
                "currentYear", Year.now().getValue());

        return templateProcessor.process(TEMPLATE_NAME, variables);
    }
}
