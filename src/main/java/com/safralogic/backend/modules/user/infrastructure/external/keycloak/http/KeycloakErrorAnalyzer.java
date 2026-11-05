package com.safralogic.backend.modules.user.infrastructure.external.keycloak.http;

import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.core.Response;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;

import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakException;

import lombok.extern.slf4j.Slf4j;

/**
 * Analisa exceções e respostas HTTP do Keycloak para identificar cenários
 * específicos.
 *
 * Usado pelo KeycloakAuthAdapter para detectar se o erro significa que o
 * usuário
 * precisa trocar a senha, e pelo KeycloakTokenRefresher para detectar refresh
 * token expirado.
 */
@Slf4j
@Component
public class KeycloakErrorAnalyzer {

    /**
     * Verifica se a exceção indica que o Keycloak exige troca de senha no primeiro
     * acesso.
     * Analisa o body da resposta HTTP e a mensagem da exceção procurando
     * palavras-chave
     * como "update_password" ou "account is not fully set up".
     */
    public boolean isPasswordChangeRequired(Exception e) {
        // Desembrulha KeycloakException se necessário
        Throwable cause = e;
        if (e instanceof KeycloakException
                && e.getCause() != null) {
            cause = e.getCause();
        }

        if (cause instanceof BadRequestException badRequest && checkBadRequestBody(badRequest)) {
            return true;
        }

        if (cause instanceof HttpClientErrorException httpError && isHttpClientErrorPasswordChange(httpError)) {
            return true;
        }

        String message = cause.getMessage();
        return message != null && containsPasswordChangeKeyword(message);
    }

    private boolean isHttpClientErrorPasswordChange(HttpClientErrorException e) {
        return containsPasswordChangeKeyword(e.getResponseBodyAsString());
    }

    /**
     * Verifica se o erro HTTP indica "invalid_grant" (refresh token expirado ou já
     * utilizado).
     * Retorna true quando o status é 400 e o body contém "invalid_grant".
     */
    public boolean isInvalidGrant(HttpClientErrorException e) {
        return e.getStatusCode() == HttpStatus.BAD_REQUEST &&
                e.getResponseBodyAsString().contains("invalid_grant");
    }

    /**
     * Verifica se a falha de login é recusa de credencial do Keycloak: o endpoint
     * /token responde 400 ou 401 com "invalid_grant" para senha errada, conta
     * desativada ou bloqueada por tentativas. Qualquer outra falha (rede, 5xx,
     * cliente mal configurado, resposta inesperada) NÃO é credencial inválida.
     */
    public boolean isCredentialRejection(Exception e) {
        Throwable cause = e instanceof KeycloakException && e.getCause() != null ? e.getCause() : e;
        if (!(cause instanceof HttpClientErrorException httpError)) {
            return false;
        }
        HttpStatus status = HttpStatus.resolve(httpError.getStatusCode().value());
        return (status == HttpStatus.BAD_REQUEST || status == HttpStatus.UNAUTHORIZED)
                && httpError.getResponseBodyAsString().contains("invalid_grant");
    }

    /**
     * Analisa o body da resposta HTTP do Keycloak para verificar se exige troca de
     * senha.
     * Procura por palavras-chave como "update_password" ou "account is not fully
     * set up".
     */
    private boolean checkBadRequestBody(BadRequestException badRequest) {
        try (Response response = badRequest.getResponse()) {
            if (response == null || !response.hasEntity()) {
                return false;
            }
            String body = response.readEntity(String.class);
            log.debug("Keycloak Error Body: {}", body);
            return containsPasswordChangeKeyword(body);
        } catch (Exception ex) {
            log.warn("Falha ao ler corpo do erro do Keycloak", ex);
            return false;
        }
    }

    /**
     * Verifica se o conteúdo contém palavras-chave que indicam necessidade de troca
     * de senha.
     */
    private boolean containsPasswordChangeKeyword(String content) {
        String lowerContent = content.toLowerCase();
        return lowerContent.contains("account is not fully set up") ||
                lowerContent.contains("update_password") ||
                lowerContent.contains("action required") ||
                lowerContent.contains("required action");
    }
}
