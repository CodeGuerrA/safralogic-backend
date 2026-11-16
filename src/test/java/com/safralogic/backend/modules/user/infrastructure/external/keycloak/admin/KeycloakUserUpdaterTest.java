package com.safralogic.backend.modules.user.infrastructure.external.keycloak.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.representations.idm.UserRepresentation;
import org.mockito.ArgumentCaptor;

import com.safralogic.backend.modules.user.infrastructure.external.keycloak.config.KeycloakPropertiesClient;

class KeycloakUserUpdaterTest {

    private final Keycloak keycloak = mock(Keycloak.class, RETURNS_DEEP_STUBS);

    @Test
    void updateEmail_setsTheNewAddressAsVerified() {
        KeycloakPropertiesClient properties = mock(KeycloakPropertiesClient.class);
        when(properties.realm()).thenReturn("safralogic");
        UserRepresentation representation = new UserRepresentation();
        representation.setEmail("antigo@fazenda.com");
        representation.setEmailVerified(false);
        when(keycloak.realm("safralogic").users().get("kc-1").toRepresentation()).thenReturn(representation);

        new KeycloakUserUpdater(keycloak, properties).updateEmail("kc-1", "novo@fazenda.com");

        ArgumentCaptor<UserRepresentation> sent = ArgumentCaptor.forClass(UserRepresentation.class);
        verify(keycloak.realm("safralogic").users().get("kc-1")).update(sent.capture());
        assertThat(sent.getValue().getEmail()).isEqualTo("novo@fazenda.com");
        assertThat(sent.getValue().isEmailVerified()).isTrue();
    }
}
