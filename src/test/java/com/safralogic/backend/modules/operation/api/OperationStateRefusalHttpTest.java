package com.safralogic.backend.modules.operation.api;

import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;
import com.safralogic.backend.shared.exception.handler.BusinessExceptionHandler;
import com.safralogic.backend.shared.exception.handler.ExceptionResponseBuilder;
import com.safralogic.backend.shared.exception.handler.GenericExceptionHandler;
import com.safralogic.backend.shared.exception.handler.I18nMessageResolver;
import com.safralogic.backend.shared.exception.handler.PersistenceExceptionHandler;
import com.safralogic.backend.shared.exception.handler.SecurityExceptionHandler;
import com.safralogic.backend.shared.exception.handler.ValidationExceptionHandler;

/**
 * A recusa da própria operação chega à API como 400 com a mensagem dela, sem serviço no meio traduzindo: a
 * entidade recusa e o tratador global responde.
 */
class OperationStateRefusalHttpTest {

    @RestController
    @RequestMapping("/probe/operations")
    static class ProbeController {
        @PatchMapping("/reopen-pending")
        void reopenPending() {
            Operation.builder().id(1L).status(OperationStatus.PENDING).build().reopen();
        }

        @PatchMapping("/complete-blank")
        void completeBlank() {
            Operation.builder().id(3L).status(OperationStatus.PENDING).build().complete("  ");
        }

        @PatchMapping("/reschedule-completed")
        void rescheduleCompleted() {
            Operation.builder().id(9L).status(OperationStatus.COMPLETED).build().reschedule(null, null);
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
    void reopeningAPendingOperation_is400WithItsMessage() throws Exception {
        mvc.perform(patch("/probe/operations/reopen-pending"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Operação não está finalizada"));
    }

    @Test
    void reschedulingACompletedOperation_is400WithItsMessage() throws Exception {
        mvc.perform(patch("/probe/operations/reschedule-completed"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Operação já finalizada"));
    }

    @Test
    void completingWithBlankNotes_is400WithItsMessage() throws Exception {
        mvc.perform(patch("/probe/operations/complete-blank"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Informe o que foi feito"));
    }
}
