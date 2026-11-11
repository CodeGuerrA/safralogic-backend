package com.safralogic.backend.modules.user.infrastructure.external.keycloak.admin;

import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;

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

    /**
     * Apaga o usuário no Keycloak (desfazer cadastro). 404 conta como sucesso: o objetivo, o usuário não
     * existir, já foi atingido.
     */
    public void deleteUser(String keycloakUserId) {
        log.info("Apagando usuario no Keycloak: keycloakId={}", keycloakUserId);

        Response response = null;
        try {
            response = keycloakAdminClient.realm(keycloakPropertiesClient.realm()).users().delete(keycloakUserId);
            int status = response.getStatus();
            if (status != Response.Status.NO_CONTENT.getStatusCode()
                    && status != Response.Status.NOT_FOUND.getStatusCode()) {
                throw new KeycloakException(KeycloakErrorCode.KEYCLOAK_USER_DELETION_FAILED,
                        "Keycloak recusou apagar o usuario: HTTP " + status, keycloakUserId);
            }
            log.info("Usuario apagado no Keycloak: keycloakId={}, status={}", keycloakUserId, status);
        } catch (WebApplicationException e) {
            log.error("Erro ao apagar usuario no Keycloak: keycloakId={}, erro={}", keycloakUserId, e.getMessage(), e);
            throw new KeycloakException(KeycloakErrorCode.KEYCLOAK_USER_DELETION_FAILED,
                    "Erro ao apagar usuario no Keycloak", keycloakUserId, e);
        } finally {
            if (response != null) {
                response.close();
            }
        }
    }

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
