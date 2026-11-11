package com.safralogic.backend.modules.user.infrastructure.external.keycloak.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import jakarta.ws.rs.WebApplicationException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.resource.RoleScopeResource;
import org.keycloak.representations.idm.RoleRepresentation;
import org.mockito.ArgumentCaptor;

import com.safralogic.backend.modules.user.infrastructure.external.keycloak.config.KeycloakPropertiesClient;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakErrorCode;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakException;

/**
 * Ao trocar o papel do sistema, só os papéis que a aplicação gerencia (UserRole) saem. As roles padrão do
 * realm, entre elas offline_access (sessão offline do aplicativo), ficam.
 */
class KeycloakRoleCleanerTest {

    private static final String KEYCLOAK_ID = "kc-123";

    private final Keycloak keycloak = mock(Keycloak.class, RETURNS_DEEP_STUBS);
    private final KeycloakRoleFinder finder = mock(KeycloakRoleFinder.class);
    private RoleScopeResource realmLevel;
    private KeycloakRoleCleaner cleaner;

    private static RoleRepresentation role(String name) {
        RoleRepresentation role = new RoleRepresentation();
        role.setName(name);
        return role;
    }

    @BeforeEach
    void setUp() {
        KeycloakPropertiesClient properties = mock(KeycloakPropertiesClient.class);
        when(properties.realm()).thenReturn("safralogic");
        realmLevel = keycloak.realm("safralogic").users().get(KEYCLOAK_ID).roles().realmLevel();
        cleaner = new KeycloakRoleCleaner(keycloak, properties, finder);
    }

    @Test
    @SuppressWarnings("unchecked")
    void removesOnlyTheRolesTheApplicationManages_keepingTheRealmDefaults() {
        when(finder.findUserRealmRoles(KEYCLOAK_ID)).thenReturn(List.of(role("default-roles-safralogic-realm"),
                role("offline_access"), role("uma_authorization"), role("DEV")));

        cleaner.removeAllRealmRoles(KEYCLOAK_ID);

        ArgumentCaptor<List<RoleRepresentation>> removed = ArgumentCaptor.forClass(List.class);
        verify(realmLevel).remove(removed.capture());
        assertThat(removed.getValue()).extracting(RoleRepresentation::getName).containsExactly("DEV");
    }

    @Test
    void onlyRealmDefaults_nothingIsRemoved() {
        when(finder.findUserRealmRoles(KEYCLOAK_ID)).thenReturn(List.of(role("default-roles-safralogic-realm"),
                role("offline_access")));

        cleaner.removeAllRealmRoles(KEYCLOAK_ID);

        verify(realmLevel, never()).remove(org.mockito.ArgumentMatchers.anyList());
    }

    @Test
    void keycloakFailureWhileListingRoles_becomesAKeycloakRoleError() {
        when(finder.findUserRealmRoles(KEYCLOAK_ID)).thenThrow(new WebApplicationException(500));

        assertThatThrownBy(() -> cleaner.removeAllRealmRoles(KEYCLOAK_ID))
                .isInstanceOfSatisfying(KeycloakException.class,
                        e -> assertThat(e.getKeycloakErrorCode()).isEqualTo(KeycloakErrorCode.KEYCLOAK_ROLE_ERROR))
                .hasCauseInstanceOf(WebApplicationException.class);
    }

    @Test
    void keycloakFailureWhileRemoving_becomesAKeycloakRoleError_notALeakedClientException() {
        when(finder.findUserRealmRoles(KEYCLOAK_ID)).thenReturn(List.of(role("DEV")));
        doThrow(new WebApplicationException(404)).when(realmLevel).remove(anyList());

        assertThatThrownBy(() -> cleaner.removeAllRealmRoles(KEYCLOAK_ID))
                .isInstanceOfSatisfying(KeycloakException.class,
                        e -> assertThat(e.getKeycloakErrorCode()).isEqualTo(KeycloakErrorCode.KEYCLOAK_ROLE_ERROR));
    }
}
