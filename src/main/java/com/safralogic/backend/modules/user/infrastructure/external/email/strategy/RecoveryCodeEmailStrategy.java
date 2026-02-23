package com.safralogic.backend.modules.user.infrastructure.external.email.strategy;

import java.time.Year;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.infrastructure.external.email.dto.RecoveryCodeEmailContent;
import com.safralogic.backend.modules.user.infrastructure.external.email.template.EmailTemplateProcessor;

import lombok.RequiredArgsConstructor;

/**
 * Estrategia para email de codigo de recuperacao de senha.
 *
 * <p>Implementa {@link EmailStrategy} para montar o email com o codigo
 * de 6 digitos usado para redefinir a senha do usuario.</p>
 *
 * <p>Variaveis injetadas no template:</p>
 * <ul>
 *   <li>{@code username} - nome do usuario</li>
 *   <li>{@code recoveryCode} - codigo de recuperacao</li>
 *   <li>{@code currentYear} - ano atual para o rodape</li>
 * </ul>
 *
 * <p>Template: {@code resources/templates/email/recovery-code.html}</p>
 *
 * @see RecoveryCodeEmailContent
 * @see EmailTemplateProcessor
 */
@Component
@RequiredArgsConstructor
public class RecoveryCodeEmailStrategy implements EmailStrategy<RecoveryCodeEmailContent> {

    private static final String TEMPLATE_NAME = "recovery-code";
    private static final String SUBJECT = "Codigo de recuperacao de senha - Best Whip Connect";

    private final EmailTemplateProcessor templateProcessor;

    /** {@inheritDoc} */
    @Override
    public String getSubject() {
        return SUBJECT;
    }

    /** {@inheritDoc} */
    @Override
    public String buildContent(RecoveryCodeEmailContent dto) {
        Map<String, Object> variables = Map.of(
                "username", dto.username(),
                "recoveryCode", dto.recoveryCode(),
                "currentYear", Year.now().getValue()
        );

        return templateProcessor.process(TEMPLATE_NAME, variables);
    }
}
