package com.safralogic.backend.shared.exception.handler;

import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.safralogic.backend.shared.exception.DomainRuleException;

/**
 * O domínio recusa sem escolher status HTTP; o tratador global responde 400 com a mensagem da chave que a
 * recusa carrega, do mesmo jeito que responde a uma exceção de negócio.
 */
class DomainRuleExceptionHandlerTest {

    static class ProbeRefusal extends DomainRuleException {
        ProbeRefusal() {
            super("agro-calculation.negative-value", "Teor negativo não é válido em análise de solo: calcium");
        }
    }

    @RestController
    @RequestMapping("/probe")
    static class ProbeController {
        @PostMapping("/calculations")
        String calculate() {
            throw new ProbeRefusal();
        }
    }

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource messages = new ResourceBundleMessageSource();
        messages.setBasename("messages");
        messages.setDefaultEncoding("UTF-8");
        messages.setFallbackToSystemLocale(false);
        I18nMessageResolver resolver = new I18nMessageResolver(messages);
        ExceptionResponseBuilder builder = new ExceptionResponseBuilder();
        AdvancedGlobalExceptionHandler advice = new AdvancedGlobalExceptionHandler(
                new ValidationExceptionHandler(resolver, builder), new BusinessExceptionHandler(resolver, builder),
                mock(SecurityExceptionHandler.class), new PersistenceExceptionHandler(resolver, builder),
                new GenericExceptionHandler(resolver, builder));
        mvc = MockMvcBuilders.standaloneSetup(new ProbeController()).setControllerAdvice(advice).build();
    }

    @Test
    void domainRefusal_is400WithTheMessageOfItsKey() throws Exception {
        mvc.perform(post("/probe/calculations"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Valor inválido para o cálculo"))
                .andExpect(jsonPath("$.path").value("/probe/calculations"))
                .andExpect(jsonPath("$.code").doesNotExist());
    }
}
