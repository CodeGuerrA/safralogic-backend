package com.safralogic.backend.modules.user.infrastructure.external.email.strategy;

import java.time.Year;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.infrastructure.external.email.dto.EmailChangeCompletedContent;
import com.safralogic.backend.modules.user.infrastructure.external.email.template.EmailTemplateProcessor;

import lombok.RequiredArgsConstructor;

/** Aviso ao endereço antigo de que a troca terminou. Template {@code email-change-completed.html}. */
@Component
@RequiredArgsConstructor
public class EmailChangeCompletedEmailStrategy implements EmailStrategy<EmailChangeCompletedContent> {

    private static final String TEMPLATE_NAME = "email-change-completed";
    private static final String SUBJECT = "O e-mail da sua conta foi trocado - SafraLogic";

    private final EmailTemplateProcessor templateProcessor;

    @Override
    public String getSubject() {
        return SUBJECT;
    }

    @Override
    public String buildContent(EmailChangeCompletedContent dto) {
        Map<String, Object> variables = Map.of(
                "username", dto.username(),
                "newEmail", dto.newEmail(),
                "supportEmail", dto.supportEmail() == null ? "" : dto.supportEmail(),
                "currentYear", Year.now().getValue());
        return templateProcessor.process(TEMPLATE_NAME, variables);
    }
}
