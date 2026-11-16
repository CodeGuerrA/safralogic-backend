package com.safralogic.backend.modules.user.infrastructure.external.email.strategy;

import java.time.Year;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.infrastructure.external.email.dto.EmailChangeCurrentAddressContent;
import com.safralogic.backend.modules.user.infrastructure.external.email.template.EmailTemplateProcessor;

import lombok.RequiredArgsConstructor;

/** E-mail ao endereço atual: confirmar a troca ou "não fui eu". Template {@code email-change-current-address.html}. */
@Component
@RequiredArgsConstructor
public class EmailChangeCurrentAddressEmailStrategy implements EmailStrategy<EmailChangeCurrentAddressContent> {

    private static final String TEMPLATE_NAME = "email-change-current-address";
    private static final String SUBJECT = "Confirme a troca do e-mail da sua conta - SafraLogic";

    private final EmailTemplateProcessor templateProcessor;

    @Override
    public String getSubject() {
        return SUBJECT;
    }

    @Override
    public String buildContent(EmailChangeCurrentAddressContent dto) {
        Map<String, Object> variables = Map.of(
                "username", dto.username(),
                "newEmail", dto.newEmail(),
                "confirmLink", dto.confirmLink(),
                "cancelLink", dto.cancelLink(),
                "validityMinutes", dto.validityMinutes(),
                "currentYear", Year.now().getValue());
        return templateProcessor.process(TEMPLATE_NAME, variables);
    }
}
