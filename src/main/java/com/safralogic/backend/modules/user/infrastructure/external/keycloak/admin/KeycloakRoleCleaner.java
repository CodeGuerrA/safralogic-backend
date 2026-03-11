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
public class KeycloakRoleCleaner {

    private final Keycloak keycloakAdminClient;
    private final KeycloakPropertiesClient keycloakPropertiesClient;
    private final KeycloakRoleFinder keycloakRoleFinder;

    public void removeAllRealmRoles(String keycloakUserId) {
        log.info("Removendo todas as roles do usuario no Keycloak");
        log.debug("keycloakUserId={}", keycloakUserId);

        try {
            List<RoleRepresentation> currentRoles = keycloakRoleFinder.findUserRealmRoles(keycloakUserId);

            if (currentRoles.isEmpty()) {
                log.info("Usuario nao possui roles para remover");
                return;
            }

            keycloakAdminClient
                    .realm(keycloakPropertiesClient.realm())
                    .users()
                    .get(keycloakUserId)
                    .roles()
                    .realmLevel()
                    .remove(currentRoles);

            log.info("Todas as roles removidas com sucesso: quantidade={}", currentRoles.size());
        } catch (WebApplicationException e) {
            log.error("Erro ao remover todas as roles no Keycloak", e);
            throw new KeycloakException(KeycloakErrorCode.KEYCLOAK_ROLE_ERROR,
                    "Erro ao remover todas as roles no Keycloak", keycloakUserId, e);
        }
    }
}
