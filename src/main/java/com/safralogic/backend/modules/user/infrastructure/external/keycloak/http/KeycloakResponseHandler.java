package com.safralogic.backend.modules.user.infrastructure.external.keycloak.http;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakIntegrationException;

import lombok.extern.slf4j.Slf4j;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakErrorCode;

/**
 * Valida a resposta HTTP recebida do Keycloak.
 *
 * Verifica se o status é 200 OK e se o body não é nulo.
 * Usado após o KeycloakHttpExecutor fazer o POST — o executor cuida dos erros HTTP,
 * este handler cuida de respostas "bem-sucedidas" mas inválidas (ex: body vazio).
 */
@Slf4j
@Component
public class KeycloakResponseHandler {

    /**
     * Extrai o body da resposta se for válida (200 OK + body não nulo).
     * Lança KeycloakIntegrationException se a resposta for inesperada.
     *
     * @param response resposta HTTP do Keycloak
     * @return o body da resposta
     */
    public <T> T handle(ResponseEntity<T> response) {
        if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
            log.info("Resposta do Keycloak processada com sucesso");
            return response.getBody();
        }
        throw new KeycloakIntegrationException(KeycloakErrorCode.KEYCLOAK_INTEGRATION_ERROR, "Falha na comunicação com Keycloak: resposta inválida.", null);
    }
}
