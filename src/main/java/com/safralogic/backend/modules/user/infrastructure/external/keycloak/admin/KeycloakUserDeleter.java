package com.safralogic.backend.modules.user.infrastructure.external.keycloak.admin;

import jakarta.ws.rs.WebApplicationException;

import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.resource.UserResource;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.infrastructure.external.keycloak.config.KeycloakPropertiesClient;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakErrorCode;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class KeycloakUserDeleter {

    private final Keycloak keycloakAdminClient;
    private final KeycloakPropertiesClient keycloakPropertiesClient;

    public void deactivateUser(String keycloakUserId) {
        log.info("Desativando usuario no Keycloak: keycloakId={}", keycloakUserId);

        try {
            UserResource userResource = keycloakAdminClient
                    .realm(keycloakPropertiesClient.realm())
                    .users()
                    .get(keycloakUserId);

            UserRepresentation userRep = userResource.toRepresentation();
            userRep.setEnabled(false);
            userResource.update(userRep);

            log.info("Usuario desativado com sucesso no Keycloak: keycloakId={}", keycloakUserId);
        } catch (WebApplicationException e) {
            log.error("Erro ao desativar usuario no Keycloak: keycloakId={}, erro={}", keycloakUserId, e.getMessage(),
                    e);
            throw new KeycloakException(KeycloakErrorCode.KEYCLOAK_USER_DELETION_FAILED,
                    "Erro ao desativar usuario no Keycloak", keycloakUserId, e);
        }
    }
}
