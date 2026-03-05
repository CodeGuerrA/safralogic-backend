package com.safralogic.backend.modules.user.infrastructure.external.keycloak.adapter;

import org.keycloak.representations.AccessTokenResponse;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.application.exception.AuthenticationException;
import com.safralogic.backend.modules.user.application.exception.LogoutException;
import com.safralogic.backend.modules.user.application.exception.UserPasswordChangeRequiredException;
import com.safralogic.backend.modules.user.domain.dto.AuthTokenResult;
import com.safralogic.backend.modules.user.domain.port.auth.AuthPort;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.auth.KeycloakAuthenticator;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.auth.KeycloakLogout;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.auth.KeycloakTokenRefresher;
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
    public AuthTokenResult authenticate(String username, String password) {
        log.info("Tentando autenticar usuario");

        try {
            AccessTokenResponse response = keycloakAuthenticate.authenticate(username, password);
            return keycloakAuthMapper.toAuthTokenResult(response);
        } catch (Exception e) {
            if (keycloakErrorAnalyzer.isPasswordChangeRequired(e)) {
                log.info("Usuario precisa definir senha permanente");
                throw new UserPasswordChangeRequiredException(UserErrorCode.MANDATORY_PASSWORD_CHANGE, "Usuário precisa definir senha permanente no primeiro acesso.", username);
            }

            log.error("Falha na autenticacao do usuario: {}", e.getMessage(), e);
            throw new AuthenticationException("Credenciais inválidas", username, e);
        }
    }

    @Override
    public AuthTokenResult refreshToken(String refreshToken) {
        log.info("Tentando atualizar token");

        try {
            AccessTokenResponse response = keycloakTokenRefresh.refreshAccessToken(refreshToken);
            return keycloakAuthMapper.toAuthTokenResult(response);
        } catch (Exception e) {
            log.error("Falha ao renovar token: {}", e.getMessage(), e);
            throw new AuthenticationException("Erro ao renovar token", (String) null, e);
        }
    }

    @Override
    public void logout(String refreshToken) {
        log.info("Realizando logout");

        try {
            keycloakLogout.logout(refreshToken);
        } catch (Exception e) {
            log.error("Falha ao realizar logout: {}", e.getMessage(), e);
            throw new LogoutException("Erro ao realizar logout", (String) null, e);
        }
    }
}
