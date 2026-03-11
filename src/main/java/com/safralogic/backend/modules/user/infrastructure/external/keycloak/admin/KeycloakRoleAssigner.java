package com.safralogic.backend.modules.user.infrastructure.external.keycloak.admin;

import java.util.List;

import jakarta.ws.rs.WebApplicationException;

import org.keycloak.admin.client.Keycloak;
import org.keycloak.representations.idm.RoleRepresentation;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.domain.enums.UserRole;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.config.KeycloakPropertiesClient;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakErrorCode;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Service para gerenciamento de roles de usuarios no Keycloak.
 * Usa a Admin API para atribuir e remover realm roles.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KeycloakRoleAssigner {

    private final Keycloak keycloakAdminClient;
    private final KeycloakPropertiesClient keycloakPropertiesClient;

    public void assignRealmRole(String keycloakUserId, UserRole role) {
        log.info("Atribuindo role ao usuario no Keycloak: role={}", role);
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
                    .add(List.of(roleRepresentation));

            log.info("Role {} atribuida com sucesso", role);
        } catch (WebApplicationException e) {
            log.error("Erro ao atribuir role no Keycloak: role={}", role, e);
            throw new KeycloakException(KeycloakErrorCode.KEYCLOAK_ROLE_ERROR,
                    "Erro ao atribuir role no Keycloak: " + role, keycloakUserId, e);
        }
    }
}
