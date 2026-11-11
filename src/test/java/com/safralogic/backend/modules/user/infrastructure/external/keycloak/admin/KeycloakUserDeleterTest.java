package com.safralogic.backend.modules.user.infrastructure.external.keycloak.admin;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.ws.rs.core.Response;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.keycloak.admin.client.Keycloak;

import com.safralogic.backend.modules.user.infrastructure.external.keycloak.config.KeycloakPropertiesClient;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakException;

class KeycloakUserDeleterTest {

    private final Keycloak keycloak = mock(Keycloak.class, RETURNS_DEEP_STUBS);
    private KeycloakUserDeleter deleter;

    @BeforeEach
    void setUp() {
        KeycloakPropertiesClient properties = mock(KeycloakPropertiesClient.class);
        when(properties.realm()).thenReturn("safralogic");
        deleter = new KeycloakUserDeleter(keycloak, properties);
    }

    private Response answer(int status) {
        Response response = mock(Response.class);
        when(response.getStatus()).thenReturn(status);
        when(keycloak.realm("safralogic").users().delete("kc-1")).thenReturn(response);
        return response;
    }

    @Test
    void deleteSucceedsOn204_andClosesTheResponse() {
        Response response = answer(204);

        deleter.deleteUser("kc-1");

        verify(response).close();
    }

    @Test
    void alreadyGone_isNotAnError() {
        answer(404);

        assertThatCode(() -> deleter.deleteUser("kc-1")).doesNotThrowAnyException();
    }

    @Test
    void anyOtherStatus_failsLoudly() {
        answer(500);

        assertThatThrownBy(() -> deleter.deleteUser("kc-1")).isInstanceOf(KeycloakException.class);
    }
}
