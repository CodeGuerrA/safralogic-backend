package com.safralogic.backend.modules.user.infrastructure.external.keycloak.adapter;

import org.keycloak.representations.AccessTokenResponse;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.domain.dto.AuthTokenResult;
import com.safralogic.backend.modules.user.domain.port.auth.AuthPort;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.auth.KeycloakAuthenticator;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.auth.KeycloakLogout;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.auth.KeycloakTokenRefresher;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakErrorCode;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakException;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.http.KeycloakErrorAnalyzer;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.mapper.KeycloakAuthMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;

/**
 * Adapter que implementa o AuthPort usando Keycloak como provedor de
 * identidade.
 * Detecta quando o usuário precisa trocar a senha temporária.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KeycloakAuthAdapter implements AuthPort {

    private final KeycloakAuthenticator keycloakAuthenticate;
    private final KeycloakErrorAnalyzer keycloakErrorAnalyzer;
    private final KeycloakTokenRefresher keycloakTokenRefresh;
    private final KeycloakLogout keycloakLogout;
    private final KeycloakAuthMapper keycloakAuthMapper;

    @Override
    public AuthTokenResult authenticate(String username, String password, boolean offlineAccess) {
        log.info("Tentando autenticar usuario");

        try {
            AccessTokenResponse response = keycloakAuthenticate.authenticate(username, password, offlineAccess);
            return keycloakAuthMapper.toAuthTokenResult(response);
        } catch (Exception e) {
            if (keycloakErrorAnalyzer.isPasswordChangeRequired(e)) {
                log.info("Usuario precisa definir senha permanente");
                throw new UserBusinessException(UserErrorCode.MANDATORY_PASSWORD_CHANGE, "Usuário precisa definir senha permanente no primeiro acesso.", username);
            }

            if (keycloakErrorAnalyzer.isCredentialRejection(e)) {
                log.warn("Keycloak recusou as credenciais do usuario");
                throw new UserBusinessException(UserErrorCode.AUTHENTICATION_FAILED, "Credenciais inválidas", username, e);
            }

            // Keycloak fora do ar ou resposta inesperada não é senha errada: 503, nunca 401
            log.error("Falha ao autenticar por indisponibilidade ou erro do Keycloak: {}", e.getMessage(), e);
            throw asKeycloakFailure(e, "autenticar");
        }
    }

    @Override
    public AuthTokenResult refreshToken(String refreshToken) {
        log.info("Tentando atualizar token");

        try {
            AccessTokenResponse response = keycloakTokenRefresh.refreshAccessToken(refreshToken);
            return keycloakAuthMapper.toAuthTokenResult(response);
        } catch (Exception e) {
            if (e instanceof KeycloakException keycloakException
                    && keycloakException.getKeycloakErrorCode() == KeycloakErrorCode.KEYCLOAK_INVALID_GRANT) {
                // Só o invalid_grant prova que a sessão acabou: o app apaga a sessão de 30 dias no 401
                log.warn("Refresh token recusado pelo Keycloak (expirado, revogado ou invalido)");
                throw new UserBusinessException(UserErrorCode.TOKEN_REFRESH_FAILED, "Erro ao renovar token", (String) null, e);
            }

            // Keycloak fora do ar não pode derrubar a sessão: 503 e o app tenta de novo depois
            log.error("Falha ao renovar token por indisponibilidade ou erro do Keycloak: {}", e.getMessage(), e);
            throw asKeycloakFailure(e, "renovar token");
        }
    }

    private static KeycloakException asKeycloakFailure(Exception e, String operation) {
        if (e instanceof KeycloakException keycloakException) {
            return keycloakException;
        }
        return new KeycloakException("Falha inesperada ao " + operation + " no Keycloak.", null, e);
    }

    @Override
    public void logout(String refreshToken) {
        log.info("Realizando logout");

        try {
            keycloakLogout.logout(refreshToken);
        } catch (Exception e) {
            log.error("Falha ao realizar logout: {}", e.getMessage(), e);
            throw new UserBusinessException(UserErrorCode.LOGOUT_FAILED, "Erro ao realizar logout", (String) null, e);
        }
    }
}
