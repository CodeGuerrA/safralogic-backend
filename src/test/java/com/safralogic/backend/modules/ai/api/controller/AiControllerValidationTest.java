package com.safralogic.backend.modules.ai.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.safralogic.backend.modules.ai.api.config.ChatJacksonConfig;
import com.safralogic.backend.modules.ai.api.dto.request.ChatRequest;
import com.safralogic.backend.modules.ai.application.facade.AiChatFacade;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;

import reactor.core.publisher.Flux;

/** Entrada do chat: mensagem obrigatória (sem arquivo), tamanho máximo e teto do anexo. */
@WebMvcTest(AiController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class, ChatJacksonConfig.class })
@ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class AiControllerValidationTest {

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private AiChatFacade aiChatFacade;

    private org.springframework.test.web.servlet.ResultActions send(String body) throws Exception {
        return mockMvc.perform(post("/api/v1/ai/stream").with(csrf()).with(jwt().jwt(t -> t.subject("user-1")))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    /*
     * Estes testes só conferem que a requisição foi aceita. Um stream que emite escreve na resposta por outra
     * thread enquanto o filtro de cabeçalhos ainda escreve nela, e o MockHttpServletResponse não é seguro para
     * isso: dava ConcurrentModificationException de vez em quando (28 erros em 1.500 repetições).
     */
    private static Flux<String> streamThatNeverEmits() {
        return Flux.never();
    }

    @Test
    void missingMessage_withoutFile_is400_andNeverReachesTheModel() throws Exception {
        send("{}").andExpect(status().isBadRequest());
        send("{\"message\":\"   \"}").andExpect(status().isBadRequest());

        verifyNoInteractions(aiChatFacade);
    }

    @Test
    void oversizedMessage_is400() throws Exception {
        send("{\"message\":\"" + "a".repeat(4001) + "\"}").andExpect(status().isBadRequest());

        verifyNoInteractions(aiChatFacade);
    }

    /** 15 MB decodificados (teto do upload de laudo) = 20.971.520 caracteres em base64. */
    @Test
    void attachmentAboveTheLaudoLimit_isRejectedByTheDtoAndTheLimitMatchesTheUpload() {
        assertThat(ChatRequest.MAX_BASE64_CHARS).isEqualTo(20_971_520);

        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            assertThat(validator.validate(new ChatRequest("leia", "A".repeat(20_971_520), "application/pdf"))).isEmpty();
            assertThat(validator.validate(new ChatRequest("leia", "A".repeat(20_971_521), "application/pdf")))
                    .hasSize(1);
        }
    }

    @Test
    void validMessage_isAccepted() throws Exception {
        when(aiChatFacade.sendMessage(any(), any(), any(), any())).thenReturn(streamThatNeverEmits());

        send("{\"message\":\"qual a época de plantio da soja?\"}").andExpect(request().asyncStarted());

        verify(aiChatFacade).sendMessage("qual a época de plantio da soja?", null, null, "user-1");
    }

    @Test
    void fileWithoutMessage_isAccepted() throws Exception {
        when(aiChatFacade.sendMessage(any(), any(), any(), any())).thenReturn(streamThatNeverEmits());

        send("{\"fileBase64\":\"JVBERi0=\",\"mimeType\":\"application/pdf\"}").andExpect(request().asyncStarted());
    }

    /**
     * O DTO aceita até 20.971.520 caracteres, mas o Jackson recusa string acima de 20.000.000 por padrão
     * (StreamReadConstraints.maxStringLength): um anexo entre os dois falharia na leitura do JSON, com erro
     * genérico, antes da validação do DTO. Este anexo (20,5 milhões) tem de chegar até o serviço.
     */
    @Test
    void attachmentBetweenTheJacksonDefaultAndTheDtoLimit_isAccepted() throws Exception {
        when(aiChatFacade.sendMessage(any(), any(), any(), any())).thenReturn(streamThatNeverEmits());
        String attachment = "A".repeat(20_500_000);

        send("{\"fileBase64\":\"" + attachment + "\",\"mimeType\":\"application/pdf\"}")
                .andExpect(request().asyncStarted());
    }
}
