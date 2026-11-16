package com.safralogic.backend.modules.user.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;

import com.safralogic.backend.modules.user.api.mapper.UserMapper;
import com.safralogic.backend.modules.user.api.security.UserAccess;
import com.safralogic.backend.modules.user.application.facade.EmailChangeFacade;
import com.safralogic.backend.modules.user.application.facade.UserModuleFacade;
import com.safralogic.backend.modules.user.domain.dto.EmailChangeConfirmationResult;
import com.safralogic.backend.modules.user.domain.dto.PendingEmailChange;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.enums.UserRole;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.config.security.filter.RateLimitingFilter;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;

/**
 * SEC-03: rotas administrativas de usuário exigem o papel DEV; rotas da própria
 * conta (e-mail e senha) aceitam o próprio usuário (sub do token) ou DEV.
 */
@WebMvcTest(UserController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class, UserAccess.class })
@ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class UserControllerAuthorizationTest {

    private static final String SELF = "kc-agronomo";
    private static final String OTHER = "kc-outro";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserModuleFacade facade;

    @MockitoBean
    private EmailChangeFacade emailChangeFacade;

    @MockitoBean
    private UserMapper userMapper;

    /* O limite de 10/min por IP de /v1/users derrubaria o teste; aqui só a autorização importa. */
    @MockitoBean
    private RateLimitingFilter rateLimitingFilter;

    @BeforeEach
    void letRequestsThrough() throws Exception {
        doAnswer(invocation -> {
            invocation.getArgument(2, FilterChain.class).doFilter(
                    invocation.getArgument(0, ServletRequest.class), invocation.getArgument(1, ServletResponse.class));
            return null;
        }).when(rateLimitingFilter).doFilter(any(), any(), any());
    }

    private static RequestPostProcessor agronomo() {
        return jwt().jwt(builder -> builder.subject(SELF))
                .authorities(new SimpleGrantedAuthority("ROLE_AGRONOMO"));
    }

    private static RequestPostProcessor dev() {
        return jwt().jwt(builder -> builder.subject("kc-dev"))
                .authorities(new SimpleGrantedAuthority("ROLE_DEV"));
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static final String ROLE_BODY = "{\"role\": \"DEV\"}";
    private static final String EMAIL_BODY = "{\"newEmail\": \"novo@exemplo.com\", \"currentPassword\": \"Atual@123\"}";
    private static final String TOKEN_BODY = "{\"token\": \"abc123\"}";
    private static final String PASSWORD_BODY = """
            {"currentPassword": "Atual@123", "newPassword": "Nova@1234", "confirmationPassword": "Nova@1234"}""";

    /* Um agrônomo não se concede DEV nem mexe em conta alheia. */
    @Test
    void agronomo_cannotUseAdministrativeRoutes() throws Exception {
        mockMvc.perform(json(post("/api/v1/users/" + SELF + "/roles"), ROLE_BODY).with(agronomo()))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/users/" + SELF + "/roles/AGRONOMO").with(agronomo()))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/users/" + OTHER).with(agronomo()))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/v1/users/" + OTHER + "/reactivate").with(agronomo()))
                .andExpect(status().isForbidden());

        verify(facade, never()).assignRole(anyString(), any());
        verify(facade, never()).removeRole(anyString(), any());
        verify(facade, never()).deleteUser(anyString());
        verify(facade, never()).reactivateUser(anyString());
    }

    @Test
    void dev_usesAdministrativeRoutes() throws Exception {
        mockMvc.perform(json(post("/api/v1/users/" + OTHER + "/roles"), ROLE_BODY).with(dev()))
                .andExpect(status().is2xxSuccessful());
        mockMvc.perform(delete("/api/v1/users/" + OTHER).with(dev()))
                .andExpect(status().is2xxSuccessful());

        verify(facade).assignRole(OTHER, UserRole.DEV);
        verify(facade).deleteUser(OTHER);
    }

    /* Trocar o e-mail alheio abre a conta pelo "esqueci a senha": só o dono, e com a senha dele. */
    @Test
    void emailChange_ofAnotherUser_isForbidden_evenForDev() throws Exception {
        mockMvc.perform(json(post("/api/v1/users/" + OTHER + "/email-change"), EMAIL_BODY).with(agronomo()))
                .andExpect(status().isForbidden());
        mockMvc.perform(json(post("/api/v1/users/" + OTHER + "/email-change"), EMAIL_BODY).with(dev()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/users/" + OTHER + "/email-change").with(agronomo()))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/users/" + OTHER + "/email-change").with(agronomo()))
                .andExpect(status().isForbidden());
        mockMvc.perform(json(patch("/api/v1/users/" + OTHER + "/password"), PASSWORD_BODY).with(agronomo()))
                .andExpect(status().isForbidden());

        verify(emailChangeFacade, never()).requestChange(anyString(), anyString(), anyString());
        verify(emailChangeFacade, never()).findPending(anyString());
        verify(emailChangeFacade, never()).cancelOwnChange(anyString());
        verify(facade, never()).changePassword(anyString(), anyString(), anyString());
    }

    @Test
    void emailChange_ofTheLoggedUser_isAcceptedWithThePassword() throws Exception {
        when(emailChangeFacade.requestChange(SELF, "novo@exemplo.com", "Atual@123"))
                .thenReturn(PendingEmailChange.requested(SELF, "novo@exemplo.com", "h1", "h2", "h3",
                        Instant.parse("2026-11-16T15:00:00Z")));

        mockMvc.perform(json(post("/api/v1/users/" + SELF + "/email-change"), EMAIL_BODY).with(agronomo()))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.pendingEmail").value("novo@exemplo.com"))
                .andExpect(jsonPath("$.expiresAt").value("2026-11-16T15:00:00Z"));
        mockMvc.perform(json(patch("/api/v1/users/" + SELF + "/password"), PASSWORD_BODY).with(agronomo()))
                .andExpect(status().is2xxSuccessful());

        verify(emailChangeFacade).requestChange(SELF, "novo@exemplo.com", "Atual@123");
        verify(facade).changePassword(SELF, "Atual@123", "Nova@1234");
    }

    /* Sem a senha atual o pedido nem chega ao serviço: 400 de validação. */
    @Test
    void emailChange_withoutThePassword_isRejected() throws Exception {
        mockMvc.perform(json(post("/api/v1/users/" + SELF + "/email-change"), "{\"newEmail\": \"novo@exemplo.com\"}")
                .with(agronomo()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(json(post("/api/v1/users/" + SELF + "/email-change"),
                "{\"newEmail\": \"novo@exemplo.com\", \"currentPassword\": \" \"}").with(agronomo()))
                .andExpect(status().isBadRequest());

        verify(emailChangeFacade, never()).requestChange(anyString(), anyString(), anyString());
    }

    /* A rota antiga trocava o e-mail sem senha: o app móvel ainda a chama, e recebe 410 com o motivo. */
    @Test
    void theOldDirectEmailRoute_answers410WithTheStandardErrorAndNeverTouchesTheAccount() throws Exception {
        mockMvc.perform(json(put("/api/v1/users/" + SELF + "/email"), "{\"email\": \"novo@exemplo.com\"}")
                .with(agronomo()))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.code").value("EMAIL_CHANGE_FLOW_CHANGED"))
                .andExpect(jsonPath("$.messages[0]").value(
                        "A troca de e-mail agora pede a sua senha e a confirmação nos dois e-mails. "
                                + "Atualize o app ou troque pelo portal."));
        verifyNoInteractions(emailChangeFacade);
        verifyNoInteractions(facade);
    }

    @Test
    void theOldDirectEmailRoute_ofAnotherUser_isForbidden() throws Exception {
        mockMvc.perform(json(put("/api/v1/users/" + OTHER + "/email"), "{\"email\": \"novo@exemplo.com\"}")
                .with(agronomo()))
                .andExpect(status().isForbidden());
    }

    @Test
    void pendingEmailChange_is200WhenThereIsOne_and204WhenNot() throws Exception {
        when(emailChangeFacade.findPending(SELF)).thenReturn(Optional.of(new PendingEmailChange(SELF,
                "novo@exemplo.com", "h1", "h2", "h3", Instant.parse("2026-11-16T15:00:00Z"), true, false)));
        mockMvc.perform(get("/api/v1/users/" + SELF + "/email-change").with(agronomo()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingEmail").value("novo@exemplo.com"))
                .andExpect(jsonPath("$.newAddressConfirmed").value(true))
                .andExpect(jsonPath("$.currentAddressConfirmed").value(false));

        when(emailChangeFacade.findPending(SELF)).thenReturn(Optional.empty());
        mockMvc.perform(get("/api/v1/users/" + SELF + "/email-change").with(agronomo()))
                .andExpect(status().isNoContent());
    }

    @Test
    void confirmingTheSecondAddress_answersCompleted_andWarnsWhenSessionsWereNotEnded() throws Exception {
        when(emailChangeFacade.confirmChange("abc123")).thenReturn(EmailChangeConfirmationResult.completed(false));
        mockMvc.perform(json(post("/api/v1/users/email-change/confirm"), TOKEN_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.sessionsEnded").value(false));
    }

    @Test
    void ownPendingChange_canBeCancelled() throws Exception {
        mockMvc.perform(delete("/api/v1/users/" + SELF + "/email-change").with(agronomo()))
                .andExpect(status().isNoContent());
        verify(emailChangeFacade).cancelOwnChange(SELF);
    }

    /* Quem abre o link do e-mail pode estar sem sessão: confirmar e cancelar são públicos (a prova é o token). */
    @Test
    void confirmAndCancelByLink_arePublic() throws Exception {
        when(emailChangeFacade.confirmChange("abc123"))
                .thenReturn(EmailChangeConfirmationResult.waitingOtherAddress());
        mockMvc.perform(json(post("/api/v1/users/email-change/confirm"), TOKEN_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WAITING_OTHER_ADDRESS"));
        mockMvc.perform(json(post("/api/v1/users/email-change/cancel"), TOKEN_BODY))
                .andExpect(status().isNoContent());

        verify(emailChangeFacade).confirmChange("abc123");
        verify(emailChangeFacade).cancelChangeByToken("abc123");
    }

    @Test
    void confirmByLink_withoutToken_isRejected() throws Exception {
        mockMvc.perform(json(post("/api/v1/users/email-change/confirm"), "{\"token\": \"\"}"))
                .andExpect(status().isBadRequest());
        verify(emailChangeFacade, never()).confirmChange(anyString());
    }

    /* Só as duas rotas de link são públicas; o pedido de troca continua exigindo login. */
    @Test
    void requestingTheChange_withoutLogin_isUnauthorized() throws Exception {
        mockMvc.perform(json(post("/api/v1/users/" + SELF + "/email-change"), EMAIL_BODY))
                .andExpect(status().isUnauthorized());
        verify(emailChangeFacade, never()).requestChange(anyString(), anyString(), anyString());
    }

    /* O primeiro acesso continua público (ainda não há token), mas leva a senha temporária. */
    @Test
    void firstAccess_staysPublic_andForwardsTheTemporaryPassword() throws Exception {
        mockMvc.perform(json(put("/api/v1/users/" + SELF + "/set-password"),
                "{\"temporaryPassword\": \"Temp@123\", \"newPassword\": \"Nova@1234\"}"))
                .andExpect(status().isNoContent());

        verify(facade).setFirstAccessPassword(SELF, "Temp@123", "Nova@1234");
    }

    @Test
    void firstAccess_withoutTemporaryPassword_isABadRequest() throws Exception {
        mockMvc.perform(json(put("/api/v1/users/" + SELF + "/set-password"), "{\"newPassword\": \"Nova@1234\"}"))
                .andExpect(status().isBadRequest());

        verify(facade, never()).setFirstAccessPassword(anyString(), anyString(), anyString());
    }

    private static final String NEW_USER_BODY = """
            {"firstName": "Maria", "lastName": "Souza", "email": "maria@exemplo.com"}""";

    /* Decisão do Carlos (2026-09-28): conta nova só por DEV; sem cadastro aberto. */
    @Test
    void createUser_withoutLoginOrWithoutDev_isRefused() throws Exception {
        mockMvc.perform(json(post("/api/v1/users"), NEW_USER_BODY))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(json(post("/api/v1/users"), NEW_USER_BODY).with(agronomo()))
                .andExpect(status().isForbidden());

        verify(facade, never()).createUser(any());
    }

    @Test
    void createUser_byDev_isCreated() throws Exception {
        when(facade.createUser(any())).thenReturn(User.builder().keycloakId("kc-nova").build());

        mockMvc.perform(json(post("/api/v1/users"), NEW_USER_BODY).with(dev()))
                .andExpect(status().isCreated());
    }
}
