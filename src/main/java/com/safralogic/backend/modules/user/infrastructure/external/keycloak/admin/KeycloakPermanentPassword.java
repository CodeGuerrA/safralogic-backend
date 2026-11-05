package com.safralogic.backend.modules.user.infrastructure.external.keycloak.admin;

import jakarta.ws.rs.ProcessingException;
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
            int status = e.getResponse().getStatus();
            log.error("Erro ao definir senha permanente para usuario com keycloakId={}, status={}", keycloakId,
                    status, e);
            // 400 é a política de senha do Keycloak recusando a senha nova; qualquer outro
            // status (5xx, 401/403 do cliente admin, 404) é falha do servidor, nunca de quem digitou
            KeycloakErrorCode errorCode = status == 400
                    ? KeycloakErrorCode.KEYCLOAK_PASSWORD_REJECTED
                    : KeycloakErrorCode.KEYCLOAK_PASSWORD_UPDATE_FAILED;
            throw new KeycloakException(errorCode, "Erro ao definir senha permanente", keycloakId, e);
        } catch (ProcessingException e) {
            log.error("Keycloak inacessivel ao definir senha permanente do usuario com keycloakId={}", keycloakId, e);
            throw new KeycloakException(KeycloakErrorCode.KEYCLOAK_CONNECTIVITY_ERROR,
                    "Keycloak inacessível ao definir senha permanente", keycloakId, e);
        }

        endAllSessions(keycloakId);
    }

    /**
     * Encerra as sessões do usuário, inclusive as offline do app: depois da troca de senha
     * e no pedido de limpeza remota. Devolve se deu certo. Na troca de senha a senha já mudou:
     * falhar aqui não desfaz a troca nem vira erro para a pessoa (ela repetiria o fluxo, e a prova de primeiro acesso e o código de
     * recuperação já foram consumidos). O erro vai para o log em nível ERROR, sem
     * senha nem token, para o alerta de operação tratar.
     */
    public boolean endAllSessions(String keycloakId) {
        try {
            keycloakAdminClient
                    .realm(keycloakPropertiesClient.realm())
                    .users()
                    .get(keycloakId)
                    .logout();
            log.info("Sessoes encerradas do usuario com keycloakId={}", keycloakId);
            return true;
        } catch (RuntimeException e) {
            log.error("Falhou ao encerrar as sessoes do usuario com keycloakId={}, erro={}",
                    keycloakId, e.getClass().getSimpleName());
            return false;
        }
    }
}
