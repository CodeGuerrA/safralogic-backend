package com.safralogic.backend.modules.user.infrastructure.external.keycloak.admin;

import java.util.List;

import org.keycloak.admin.client.Keycloak;
import org.keycloak.representations.idm.RoleRepresentation;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.domain.enums.UserRole;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.config.KeycloakPropertiesClient;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakErrorCode;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakException;

import jakarta.ws.rs.WebApplicationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class KeycloakRoleRemover {

    private final Keycloak keycloakAdminClient;
    private final KeycloakPropertiesClient keycloakPropertiesClient;

    public void removeRealmRole(String keycloakUserId, UserRole role) {
        log.info("Removendo role do usuario no Keycloak: role={}", role);
        log.debug("keycloakUserId={}", keycloakUserId);

        try {
            RoleRepresentation roleRepresentation = keycloakAdminClient
                    .realm(keycloakPropertiesClient.realm())
                    .roles()
                    .get(role.name())
                    .toRepresentation();

            keycloakAdminClient
                    .realm(keycloakPropertiesClient.realm())
                    .users()
                    .get(keycloakUserId)
                    .roles()
                    .realmLevel()
                    .remove(List.of(roleRepresentation));

            log.info("Role {} removida com sucesso", role);
        } catch (WebApplicationException e) {
            log.error("Erro ao remover role no Keycloak: role={}", role, e);
            throw new KeycloakException(KeycloakErrorCode.KEYCLOAK_ROLE_ERROR,
                    "Erro ao remover role no Keycloak: " + role, keycloakUserId, e);
        }
    }

}
