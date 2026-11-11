package com.safralogic.backend.shared.exception.handler;

import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * A gravação de um registro que outra requisição excluiu no meio sobe do adapter como
 * {@link ObjectOptimisticLockingFailureException}; o tratador global responde 404, não 500.
 */
class PersistenceExceptionHandlerRecordGoneTest {

    @RestController
    @RequestMapping("/probe")
    static class ProbeController {
        @PutMapping("/records/1")
        String edit() {
            throw new ObjectOptimisticLockingFailureException("Record", 1L);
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
                new ValidationExceptionHandler(resolver, builder), mock(BusinessExceptionHandler.class),
                mock(SecurityExceptionHandler.class), new PersistenceExceptionHandler(resolver, builder),
                new GenericExceptionHandler(resolver, builder));
        mvc = MockMvcBuilders.standaloneSetup(new ProbeController()).setControllerAdvice(advice).build();
    }

    @Test
    void editOfARecordDeletedMeanwhile_is404() throws Exception {
        mvc.perform(put("/probe/records/1"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/probe/records/1"));
    }
}
