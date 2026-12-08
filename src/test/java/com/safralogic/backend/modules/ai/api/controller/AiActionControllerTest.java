package com.safralogic.backend.modules.ai.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.safralogic.backend.modules.ai.api.config.ChatJacksonConfig;
import com.safralogic.backend.modules.ai.application.exception.InvalidActionInputException;
import com.safralogic.backend.modules.ai.application.exception.PendingActionNotFoundException;
import com.safralogic.backend.modules.ai.application.service.PendingActionService;
import com.safralogic.backend.modules.ai.domain.enums.RequiredInput;
import com.safralogic.backend.modules.ai.domain.model.ActionInput;
import com.safralogic.backend.modules.ai.domain.model.ActionOutcome;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;

/**
 * O clique em Confirmar, Cancelar e Desfazer: o cliente manda só o id no caminho, o dono vem do token, e a
 * ação de outra pessoa (ou vencida) responde 404.
 */
@WebMvcTest(AiActionController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class, ChatJacksonConfig.class })
@ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class AiActionControllerTest {

    private static final UUID ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private PendingActionService pendingActionService;

    private ResultActions click(String action, String subject, String body) throws Exception {
        return mockMvc.perform(post("/api/v1/ai/actions/{id}/{action}", ID, action).with(csrf())
                .with(jwt().jwt(t -> t.subject(subject))).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void confirm_usesTheSubjectOfTheToken_andIgnoresAnythingInTheBodyButTheDocument() throws Exception {
        when(pendingActionService.confirm(eq(ID), eq("kc-dono"), any()))
                .thenReturn(ActionOutcome.saved("Fazenda Esperança cadastrada.", "/fazendas/12", null));

        // O cliente tenta mandar tipo, dados e até outro dono: nada disso chega ao serviço.
        click("confirm", "kc-dono", "{\"type\":\"DELETE\",\"ownerId\":\"kc-outro\",\"name\":\"X\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SAVED"))
                .andExpect(jsonPath("$.message").value("Fazenda Esperança cadastrada."))
                .andExpect(jsonPath("$.link").value("/fazendas/12"));

        verify(pendingActionService).confirm(ID, "kc-dono", ActionInput.NONE);
    }

    @Test
    void confirm_withTheDocumentTypedOnTheCard_passesItToTheService() throws Exception {
        when(pendingActionService.confirm(eq(ID), eq("kc-dono"), any()))
                .thenReturn(ActionOutcome.saved("Produtor Ana cadastrado.", "/produtores/7", null));

        click("confirm", "kc-dono", "{\"document\":\"529.982.247-25\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SAVED"));

        verify(pendingActionService).confirm(ID, "kc-dono", new ActionInput("529.982.247-25"));
    }

    @Test
    void confirm_withoutBodyNorContentType_stillWorks_forActionsThatNeedNoTyping() throws Exception {
        when(pendingActionService.confirm(eq(ID), eq("kc-dono"), any()))
                .thenReturn(ActionOutcome.saved("Fazenda Esperança cadastrada.", "/fazendas/12", null));

        mockMvc.perform(post("/api/v1/ai/actions/{id}/confirm", ID).with(csrf())
                .with(jwt().jwt(t -> t.subject("kc-dono"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SAVED"));

        verify(pendingActionService).confirm(ID, "kc-dono", ActionInput.NONE);
    }

    @Test
    void confirm_withAMissingOrInvalidDocument_is400_withTheMessageAndTheStableCode() throws Exception {
        when(pendingActionService.confirm(eq(ID), eq("kc-dono"), any()))
                .thenThrow(new InvalidActionInputException(RequiredInput.DOCUMENT));

        click("confirm", "kc-dono", "{\"document\":\"529.982.247-26\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Informe um CPF ou CNPJ válido."))
                .andExpect(jsonPath("$.code").value("INVALID_DOCUMENT"))
                .andExpect(content().string(not(containsString("529"))));
    }

    @Test
    void confirm_ofAnotherUsersAction_is404() throws Exception {
        when(pendingActionService.confirm(eq(ID), eq("kc-intruso"), any())).thenThrow(new PendingActionNotFoundException());

        click("confirm", "kc-intruso", "{}").andExpect(status().isNotFound());
    }

    @Test
    void cancelAndUndo_alsoAnswer404_whenTheActionIsNotTheirsOrExpired() throws Exception {
        when(pendingActionService.cancel(ID, "kc-intruso")).thenThrow(new PendingActionNotFoundException());
        when(pendingActionService.undo(ID, "kc-intruso")).thenThrow(new PendingActionNotFoundException());

        click("cancel", "kc-intruso", "{}").andExpect(status().isNotFound());
        click("undo", "kc-intruso", "{}").andExpect(status().isNotFound());
    }

    @Test
    void undo_returnsTheUndoneStatus() throws Exception {
        when(pendingActionService.undo(ID, "kc-dono")).thenReturn(ActionOutcome.undone("Voltou.", "/fazendas/12"));

        click("undo", "kc-dono", "{}").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UNDONE"));
    }

    @Test
    void cancel_returnsCancelled_andFailedOutcomesStayHttp200() throws Exception {
        when(pendingActionService.cancel(ID, "kc-dono")).thenReturn(ActionOutcome.cancelled());
        when(pendingActionService.confirm(eq(ID), eq("kc-dono"), any()))
                .thenReturn(ActionOutcome.failed("Safra encerrada: não aceita novas operações."));

        click("cancel", "kc-dono", "{}").andExpect(jsonPath("$.status").value("CANCELLED"));
        click("confirm", "kc-dono", "{}").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.message").value("Safra encerrada: não aceita novas operações."));
    }

    @Test
    void idThatIsNotAUuid_is400_andNeverReachesTheService() throws Exception {
        mockMvc.perform(post("/api/v1/ai/actions/{id}/confirm", "abc").with(csrf())
                .with(jwt().jwt(t -> t.subject("kc-dono")))).andExpect(status().isBadRequest());

        verifyNoInteractions(pendingActionService);
    }

    @Test
    void withoutAToken_isRejected_andNeverReachesTheService() throws Exception {
        mockMvc.perform(post("/api/v1/ai/actions/{id}/confirm", ID).with(csrf()))
                .andExpect(status().isUnauthorized());

        verify(pendingActionService, never()).confirm(any(), any(), any());
    }
}
