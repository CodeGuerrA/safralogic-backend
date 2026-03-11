package com.safralogic.backend.modules.user.infrastructure.external.keycloak.http;

import java.util.function.Consumer;

import org.springframework.http.HttpEntity;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakErrorCode;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Centraliza a execução de chamadas HTTP POST ao Keycloak.
 *
 * Evita duplicar o bloco try-catch de tratamento de erros HTTP em cada classe
 * (KeycloakAuthenticator, KeycloakTokenRefresher, KeycloakLogout).
 *
 * - HttpClientErrorException (ex: 400, 401) → KeycloakException(KEYCLOAK_INTEGRATION_ERROR)
 * - RestClientException (ex: timeout, conexão recusada) → KeycloakException(KEYCLOAK_CONNECTIVITY_ERROR)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KeycloakHttpExecutor {

    private final RestTemplate restTemplate;

    /**
     * Executa um POST ao Keycloak com tratamento de erro padrão.
     *
     * @param url           URL do endpoint Keycloak (ex: /token, /logout)
     * @param request       corpo da requisição (form-urlencoded)
     * @param responseType  tipo esperado na resposta (ex:
     *                      AccessTokenResponse.class, Void.class)
     * @param operationName nome da operação para mensagens de log/erro (ex:
     *                      "autenticar", "renovar token")
     * @return a resposta do Keycloak
     */
    public <T> ResponseEntity<T> execute(String url, HttpEntity<MultiValueMap<String, String>> request,
            Class<T> responseType, String operationName) {
        return execute(url, request, responseType, operationName, null);
    }

    /**
     * Executa um POST ao Keycloak com tratamento de erro customizável.
     *
     * O clientErrorHandler permite tratar casos específicos ANTES do tratamento
     * genérico.
     * Exemplo: o KeycloakTokenRefresher usa para verificar "invalid_grant" (token
     * expirado)
     * e lançar uma exceção com mensagem específica. Se o handler não lançar
     * exceção,
     * o tratamento genérico é executado normalmente.
     *
     * @param clientErrorHandler callback opcional executado quando ocorre
     *                           HttpClientErrorException.
     *                           Se lançar exceção dentro do callback, interrompe o
     *                           fluxo.
     *                           Se não lançar, o tratamento genérico continua.
     */
    public <T> ResponseEntity<T> execute(String url, HttpEntity<MultiValueMap<String, String>> request,
            Class<T> responseType, String operationName,
            Consumer<HttpClientErrorException> clientErrorHandler) {
        try {
            return restTemplate.postForEntity(url, request, responseType);
        } catch (HttpClientErrorException e) {
            // Permite tratamento específico antes do genérico (ex: verificar invalid_grant)
            if (clientErrorHandler != null) {
                clientErrorHandler.accept(e); // pode lançar exceção específica aqui
            }
            // Tratamento genérico: erro de comunicação com Keycloak (400, 401, etc)
            log.error("Erro de cliente ao {}: {} - {}", operationName, e.getStatusCode(),
                    e.getResponseBodyAsString());
            throw new KeycloakException(KeycloakErrorCode.KEYCLOAK_INTEGRATION_ERROR,
                    "Erro na comunicação com Keycloak ao " + operationName + ".", null, e);
        } catch (RestClientException e) {
            // Erro de rede: timeout, conexão recusada, DNS, etc
            log.error("Erro ao {}", operationName, e);
            throw new KeycloakException(KeycloakErrorCode.KEYCLOAK_CONNECTIVITY_ERROR,
                    "Erro de rede ao tentar " + operationName + ". Tente novamente mais tarde.", null, e);
        }
    }
}
