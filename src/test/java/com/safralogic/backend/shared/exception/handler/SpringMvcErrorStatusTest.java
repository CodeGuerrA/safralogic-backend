package com.safralogic.backend.shared.exception.handler;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Erro de quem chamou (id fora do formato, parâmetro faltando, rota inexistente, método errado) tem o status
 * próprio do Spring MVC, no mesmo corpo de erro da API. Só o que ninguém previu é 500, sem vazar detalhe.
 */
class SpringMvcErrorStatusTest {

    @RestController
    @RequestMapping("/probe")
    static class ProbeController {
        @GetMapping("/items/{id}")
        String item(@PathVariable Long id) {
            return "ok";
        }

        @GetMapping("/search")
        String search(@RequestParam String term) {
            return term;
        }

        @GetMapping("/boom")
        String boom() {
            throw new IllegalStateException("senha-do-banco=abc123");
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
                mock(SecurityExceptionHandler.class), mock(PersistenceExceptionHandler.class),
                new GenericExceptionHandler(resolver, builder));
        mvc = MockMvcBuilders.standaloneSetup(new ProbeController()).setControllerAdvice(advice).build();
    }

    @Test
    void notNumericId_is400() throws Exception {
        mvc.perform(get("/probe/items/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/probe/items/abc"))
                .andExpect(jsonPath("$.messages").isArray());
    }

    @Test
    void missingRequiredParameter_is400() throws Exception {
        mvc.perform(get("/probe/search")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void unknownRoute_is404() throws Exception {
        mvc.perform(get("/probe/nao-existe")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void wrongMethod_is405WithTheAllowHeader() throws Exception {
        mvc.perform(delete("/probe/search")).andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Allow", containsString("GET")));
    }

    @Test
    void unexpectedError_stays500_withoutLeakingTheCause() throws Exception {
        mvc.perform(get("/probe/boom")).andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(content().string(not(containsString("senha-do-banco"))));
    }
}
