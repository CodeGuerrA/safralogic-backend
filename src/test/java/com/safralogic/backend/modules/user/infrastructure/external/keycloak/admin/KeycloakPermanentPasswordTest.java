package com.safralogic.backend.modules.user.infrastructure.external.keycloak.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.resource.UserResource;
import org.keycloak.representations.idm.CredentialRepresentation;
import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.user.infrastructure.external.keycloak.config.KeycloakPropertiesClient;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakErrorCode;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakException;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.factory.CredentialFactory;

/**
 * O 401 é reservado a "credencial/sessão inválida": o app lê 401 da troca de senha
 * como "senha temporária não confere". Falha do Keycloak ao gravar a senha tem
 * status próprio.
 */
class KeycloakPermanentPasswordTest {

    private static final String KEYCLOAK_ID = "kc-123";

    private Keycloak keycloakAdminClient;
    private UserResource userResource;
    private KeycloakPermanentPassword permanentPassword;

    @BeforeEach
    void setUp() {
        keycloakAdminClient = mock(Keycloak.class, RETURNS_DEEP_STUBS);
        userResource = mock(UserResource.class);
        KeycloakPropertiesClient properties = mock(KeycloakPropertiesClient.class);
        when(properties.realm()).thenReturn("safralogic");
        when(keycloakAdminClient.realm("safralogic").users().get(KEYCLOAK_ID)).thenReturn(userResource);

        CredentialFactory credentialFactory = mock(CredentialFactory.class);
        when(credentialFactory.createPermanentPassword("Nova#Senha1")).thenReturn(new CredentialRepresentation());

        permanentPassword = new KeycloakPermanentPassword(keycloakAdminClient, properties, credentialFactory);
    }

    @Test
    void should_Return400_when_KeycloakRejectsPasswordByPolicy() {
        doThrow(new WebApplicationException(Response.status(400).build())).when(userResource).resetPassword(any());

        assertThatThrownBy(() -> permanentPassword.setPermanentPassword(KEYCLOAK_ID, "Nova#Senha1"))
                .isInstanceOfSatisfying(KeycloakException.class, ex -> {
                    assertThat(ex.getKeycloakErrorCode()).isEqualTo(KeycloakErrorCode.KEYCLOAK_PASSWORD_REJECTED);
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                });
    }

    @Test
    void should_Return503_when_KeycloakFailsToStorePassword() {
        doThrow(new WebApplicationException(Response.status(500).build())).when(userResource).resetPassword(any());

        assertThatThrownBy(() -> permanentPassword.setPermanentPassword(KEYCLOAK_ID, "Nova#Senha1"))
                .isInstanceOfSatisfying(KeycloakException.class, ex -> {
                    assertThat(ex.getKeycloakErrorCode()).isEqualTo(KeycloakErrorCode.KEYCLOAK_PASSWORD_UPDATE_FAILED);
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                });
    }

    @Test
    void should_Return503_when_KeycloakAdminClientIsNotAuthorized() {
        // 401/403 do cliente admin é configuração quebrada do servidor, não erro de quem digitou
        doThrow(new WebApplicationException(Response.status(403).build())).when(userResource).resetPassword(any());

        assertThatThrownBy(() -> permanentPassword.setPermanentPassword(KEYCLOAK_ID, "Nova#Senha1"))
                .isInstanceOfSatisfying(KeycloakException.class,
                        ex -> assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }

    @Test
    void should_Return503_when_KeycloakIsUnreachable() {
        doThrow(new ProcessingException("Connection refused")).when(userResource).resetPassword(any());

        assertThatThrownBy(() -> permanentPassword.setPermanentPassword(KEYCLOAK_ID, "Nova#Senha1"))
                .isInstanceOfSatisfying(KeycloakException.class, ex -> {
                    assertThat(ex.getKeycloakErrorCode()).isEqualTo(KeycloakErrorCode.KEYCLOAK_CONNECTIVITY_ERROR);
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                });
    }

    @Test
    void should_EndSessions_when_PasswordIsStored() {
        permanentPassword.setPermanentPassword(KEYCLOAK_ID, "Nova#Senha1");

        verify(userResource).logout();
    }

    @Test
    void endAllSessions_tellsWhetherKeycloakConfirmed() {
        assertThat(permanentPassword.endAllSessions(KEYCLOAK_ID)).isTrue();
        verify(userResource).logout();
    }

    @Test
    void endAllSessions_swallowsTheFailureAndReturnsFalse() {
        doThrow(new ProcessingException("Connection refused")).when(userResource).logout();

        assertThat(permanentPassword.endAllSessions(KEYCLOAK_ID)).isFalse();
    }
}
