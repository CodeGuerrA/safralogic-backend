package com.safralogic.backend.modules.user.infrastructure.external.email.strategy;

import java.time.Year;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.infrastructure.external.email.dto.EmailChangeNoticeContent;
import com.safralogic.backend.modules.user.infrastructure.external.email.template.EmailTemplateProcessor;

import lombok.RequiredArgsConstructor;

/** Aviso ao endereço antigo de que a troca foi pedida. Template {@code email-change-notice.html}. */
@Component
@RequiredArgsConstructor
public class EmailChangeNoticeEmailStrategy implements EmailStrategy<EmailChangeNoticeContent> {

    private static final String TEMPLATE_NAME = "email-change-notice";
    private static final String SUBJECT = "Pedido para trocar o e-mail da sua conta - SafraLogic";

    private final EmailTemplateProcessor templateProcessor;

    @Override
    public String getSubject() {
        return SUBJECT;
    }

    @Override
    public String buildContent(EmailChangeNoticeContent dto) {
        Map<String, Object> variables = Map.of(
                "username", dto.username(),
                "newEmail", dto.newEmail(),
                "cancelLink", dto.cancelLink(),
                "validityMinutes", dto.validityMinutes(),
                "currentYear", Year.now().getValue());
        return templateProcessor.process(TEMPLATE_NAME, variables);
    }
}
