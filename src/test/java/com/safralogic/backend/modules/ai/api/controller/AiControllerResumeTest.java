package com.safralogic.backend.modules.ai.api.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.safralogic.backend.modules.ai.api.config.ChatJacksonConfig;
import com.safralogic.backend.modules.ai.application.facade.AiChatFacade;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;

import reactor.core.publisher.Flux;

/** Os botões do cartão da tarefa em espera: a tarefa é sempre a da pessoa do token. */
@WebMvcTest(AiController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class, ChatJacksonConfig.class })
@ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class AiControllerResumeTest {

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private AiChatFacade aiChatFacade;

    @Test
    void resumeSuspendedTask_jwtSubject_streamsTheFacadeReplyForThatPerson() throws Exception {
        when(aiChatFacade.resume("user-1")).thenReturn(Flux.just("Qual a medida?", "{\"event\":\"done\"}"));

        MvcResult started = mockMvc.perform(post("/api/v1/ai/suspended-task/resume").with(csrf())
                .with(jwt().jwt(t -> t.subject("user-1"))))
                .andExpect(request().asyncStarted()).andReturn();
        started.getAsyncResult(5000); // espera o fluxo terminar: o emissor escreve em outra thread
        mockMvc.perform(asyncDispatch(started)).andExpect(status().isOk())
                .andExpect(content().string(containsString("{\"delta\":\"Qual a medida?\"}")))
                .andExpect(content().string(containsString("{\"event\":\"done\"}")));

        verify(aiChatFacade).resume("user-1");
    }

    @Test
    void discardSuspendedTask_jwtSubject_streamsTheDiscardText() throws Exception {
        when(aiChatFacade.discard("user-1")).thenReturn(Flux.just("Tarefa descartada.", "{\"event\":\"done\"}"));

        MvcResult started = mockMvc.perform(delete("/api/v1/ai/suspended-task").with(csrf())
                .with(jwt().jwt(t -> t.subject("user-1"))).accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(request().asyncStarted()).andReturn();
        started.getAsyncResult(5000); // espera o fluxo terminar: o emissor escreve em outra thread
        mockMvc.perform(asyncDispatch(started)).andExpect(status().isOk())
                .andExpect(content()
                        .string(containsString("{\"delta\":\"Tarefa descartada.\"}")))
                .andExpect(content().string(containsString("{\"event\":\"done\"}")));

        verify(aiChatFacade).discard("user-1");
    }

    @Test
    void suspendedTaskButtons_withoutJwt_areUnauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/ai/suspended-task/resume").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/v1/ai/suspended-task").with(csrf())).andExpect(status().isUnauthorized());

        verifyNoInteractions(aiChatFacade);
    }
}
