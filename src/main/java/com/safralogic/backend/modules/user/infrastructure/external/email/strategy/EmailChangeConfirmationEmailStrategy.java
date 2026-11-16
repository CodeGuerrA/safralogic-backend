package com.safralogic.backend.modules.user.infrastructure.external.email.strategy;

import java.time.Year;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.infrastructure.external.email.dto.EmailChangeConfirmationContent;
import com.safralogic.backend.modules.user.infrastructure.external.email.template.EmailTemplateProcessor;

import lombok.RequiredArgsConstructor;

/** E-mail ao endereço novo, com o link que confirma a troca. Template {@code email-change-confirmation.html}. */
@Component
@RequiredArgsConstructor
public class EmailChangeConfirmationEmailStrategy implements EmailStrategy<EmailChangeConfirmationContent> {

    private static final String TEMPLATE_NAME = "email-change-confirmation";
    private static final String SUBJECT = "Confirme seu novo e-mail - SafraLogic";

    private final EmailTemplateProcessor templateProcessor;

    @Override
    public String getSubject() {
        return SUBJECT;
    }

    @Override
    public String buildContent(EmailChangeConfirmationContent dto) {
        Map<String, Object> variables = Map.of(
                "username", dto.username(),
                "link", dto.link(),
                "validityMinutes", dto.validityMinutes(),
                "currentYear", Year.now().getValue());
        return templateProcessor.process(TEMPLATE_NAME, variables);
    }
}
