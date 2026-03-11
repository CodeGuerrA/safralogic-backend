package com.safralogic.backend.modules.user.infrastructure.external.keycloak.admin;

import java.util.List;

import jakarta.ws.rs.WebApplicationException;

import org.keycloak.admin.client.Keycloak;
import org.keycloak.representations.idm.RoleRepresentation;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.infrastructure.external.keycloak.config.KeycloakPropertiesClient;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakErrorCode;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class KeycloakRoleFinder {

    private final Keycloak keycloakAdminClient;
    private final KeycloakPropertiesClient keycloakPropertiesClient;

    public List<RoleRepresentation> findUserRealmRoles(String keycloakUserId) {
        log.info("Consultando roles do usuario no Keycloak");
        log.debug("keycloakUserId={}", keycloakUserId);

        try {
            List<RoleRepresentation> roles = keycloakAdminClient
                    .realm(keycloakPropertiesClient.realm())
                    .users()
                    .get(keycloakUserId)
                    .roles()
                    .realmLevel()
                    .listAll();

            log.info("Roles encontradas: quantidade={}", roles.size());
            return roles;
        } catch (WebApplicationException e) {
            log.error("Erro ao consultar roles no Keycloak", e);
            throw new KeycloakException(KeycloakErrorCode.KEYCLOAK_ROLE_ERROR, "Erro ao consultar roles no Keycloak",
                    keycloakUserId, e);
        }
    }
}
