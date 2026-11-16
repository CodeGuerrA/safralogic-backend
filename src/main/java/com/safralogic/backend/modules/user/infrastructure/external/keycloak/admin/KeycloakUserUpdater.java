package com.safralogic.backend.modules.user.infrastructure.external.keycloak.admin;

import jakarta.ws.rs.WebApplicationException;

import org.keycloak.admin.client.Keycloak;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.infrastructure.external.keycloak.config.KeycloakPropertiesClient;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakException;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakErrorCode;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class KeycloakUserUpdater {

    private final Keycloak keycloakAdminClient;
    private final KeycloakPropertiesClient keycloakPropertiesClient;

    public void updateEmail(String keycloakId, String email) {
        log.info("Atualizando email do usuario no Keycloak: keycloakId={}", keycloakId);

        try {
            UserRepresentation user = keycloakAdminClient.realm(keycloakPropertiesClient.realm())
                    .users()
                    .get(keycloakId)
                    .toRepresentation();

            if (user == null) {
                log.error("Usuario nao encontrado no Keycloak: keycloakId={}", keycloakId);
                throw new KeycloakException(KeycloakErrorCode.KEYCLOAK_USER_NOT_FOUND, "Usuario nao encontrado no Keycloak", keycloakId);
            }

            user.setEmail(email);
            // O dono do endereço novo abriu o link enviado a ele: o endereço está verificado
            user.setEmailVerified(true);

            keycloakAdminClient.realm(keycloakPropertiesClient.realm())
                    .users()
                    .get(keycloakId)
                    .update(user);

            log.info("Email atualizado com sucesso no Keycloak: keycloakId={}", keycloakId);
        } catch (KeycloakException e) {
            throw e;
        } catch (WebApplicationException e) {
            log.error("Erro ao atualizar email no Keycloak: keycloakId={}, erro={}", keycloakId, e.getMessage(), e);
            throw new KeycloakException(KeycloakErrorCode.KEYCLOAK_USER_UPDATE_FAILED, "Erro ao atualizar email no Keycloak", keycloakId, e);
        }
    }
}
