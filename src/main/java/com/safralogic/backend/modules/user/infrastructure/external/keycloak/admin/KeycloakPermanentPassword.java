package com.safralogic.backend.modules.user.infrastructure.external.keycloak.admin;

import jakarta.ws.rs.WebApplicationException;

import org.keycloak.admin.client.Keycloak;
import org.keycloak.representations.idm.CredentialRepresentation;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.infrastructure.external.keycloak.config.KeycloakPropertiesClient;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakErrorCode;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakException;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.factory.CredentialFactory;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class KeycloakPermanentPassword {

    private final Keycloak keycloakAdminClient;
    private final KeycloakPropertiesClient keycloakPropertiesClient;
    private final CredentialFactory credentialFactory;

    public void setPermanentPassword(String keycloakId, String newPassword) {
        log.info("Definindo senha permanente para o usuario com keycloakId={}", keycloakId);

        try {
            CredentialRepresentation credential = credentialFactory.createPermanentPassword(newPassword);

            keycloakAdminClient
                    .realm(keycloakPropertiesClient.realm())
                    .users()
                    .get(keycloakId)
                    .resetPassword(credential);

            log.info("Senha permanente definida com sucesso para o usuario com keycloakId={}", keycloakId);
        } catch (WebApplicationException e) {
            log.error("Erro ao definir senha permanente para usuario com keycloakId={}, erro={}", keycloakId,
                    e.getMessage(), e);
            throw new KeycloakException(KeycloakErrorCode.KEYCLOAK_PASSWORD_UPDATE_FAILED,
                    "Erro ao definir senha permanente", keycloakId, e);
        }
    }
}
