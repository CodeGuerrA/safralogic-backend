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

        endAllSessions(keycloakId);
    }

    /**
     * Encerra as sessões do usuário, inclusive as offline do app, depois da troca de
     * senha. A senha já mudou: falhar aqui não desfaz a troca nem vira erro para a
     * pessoa (ela repetiria o fluxo, e a prova de primeiro acesso e o código de
     * recuperação já foram consumidos). O erro vai para o log em nível ERROR, sem
     * senha nem token, para o alerta de operação tratar.
     */
    private void endAllSessions(String keycloakId) {
        try {
            keycloakAdminClient
                    .realm(keycloakPropertiesClient.realm())
                    .users()
                    .get(keycloakId)
                    .logout();
            log.info("Sessoes encerradas apos troca de senha do usuario com keycloakId={}", keycloakId);
        } catch (RuntimeException e) {
            log.error("Senha trocada, mas falhou ao encerrar as sessoes do usuario com keycloakId={}, erro={}",
                    keycloakId, e.getClass().getSimpleName());
        }
    }
}
