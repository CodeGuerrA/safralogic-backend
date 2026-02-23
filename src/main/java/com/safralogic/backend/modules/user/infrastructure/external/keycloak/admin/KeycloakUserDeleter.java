package com.safralogic.backend.modules.user.infrastructure.external.keycloak.admin;

import jakarta.ws.rs.WebApplicationException;

import org.keycloak.admin.client.Keycloak;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.infrastructure.external.keycloak.config.KeycloakPropertiesClient;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakDeletionException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class KeycloakUserDeleter {

    private final Keycloak keycloakAdminClient;
    private final KeycloakPropertiesClient keycloakPropertiesClient;

    public void deleteUser(String keycloakUserId) {
        log.info("Deletando usuario no Keycloak: keycloakId={}", keycloakUserId);

        try {
            keycloakAdminClient
                    .realm(keycloakPropertiesClient.realm())
                    .users()
                    .get(keycloakUserId)
                    .remove();

            log.info("Usuario deletado com sucesso no Keycloak: keycloakId={}", keycloakUserId);
        } catch (WebApplicationException e) {
            log.error("Erro ao deletar usuario no Keycloak: keycloakId={}, erro={}", keycloakUserId, e.getMessage(), e);
            throw new KeycloakDeletionException("Erro ao deletar usuario no Keycloak", keycloakUserId, e);
        }
    }
}
