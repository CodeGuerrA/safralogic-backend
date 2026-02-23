package com.safralogic.backend.modules.user.infrastructure.external.email.template;

import java.util.Map;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.thymeleaf.context.Context;
import org.thymeleaf.exceptions.TemplateProcessingException;
import org.thymeleaf.spring6.SpringTemplateEngine;

import com.safralogic.backend.modules.user.infrastructure.external.email.exception.EmailTemplateException;

import lombok.extern.slf4j.Slf4j;

/**
 * Processador de templates de email usando Thymeleaf.
 *
 * <p>Recebe o nome do template e um mapa de variaveis, renderiza o HTML
 * usando o {@code emailTemplateEngine} configurado no {@link EmailTemplateConfig}.</p>
 *
 * <p>Os templates ficam em {@code resources/templates/email/*.html} e sao
 * resolvidos automaticamente pelo {@code emailTemplateResolver}.</p>
 *
 * <p>Em caso de erro no processamento (template ausente, variavel faltando, etc),
 * lanca {@link EmailTemplateException}.</p>
 *
 * @see EmailTemplateConfig
 * @see EmailTemplateException
 */
@Slf4j
@Component
public class EmailTemplateProcessor {

    private final SpringTemplateEngine templateEngine;

    /**
     * @param templateEngine engine Thymeleaf dedicada para email (bean {@code emailTemplateEngine})
     */
    public EmailTemplateProcessor(@Qualifier("emailTemplateEngine") SpringTemplateEngine templateEngine) {
        this.templateEngine = templateEngine;
    }

    /**
     * Renderiza um template Thymeleaf com as variaveis fornecidas.
     *
     * @param templateName nome do template (sem extensao, ex: "welcome-email")
     * @param variables    mapa de variaveis para injetar no template
     * @return HTML renderizado pronto para envio
     * @throws EmailTemplateException se ocorrer erro no processamento do template
     */
    public String process(String templateName, Map<String, Object> variables) {
        log.debug("Processando template: {}", templateName);

        try {
            Context context = new Context();
            context.setVariables(variables);
            return templateEngine.process(templateName, context);

        } catch (TemplateProcessingException e) {
            log.error("Erro ao processar template {}: {}", templateName, e.getMessage());
            throw new EmailTemplateException(
                    "Erro ao processar template '" + templateName + "': " + e.getMessage(),
                    null,
                    e);
        }
    }
}
