package com.safralogic.backend.modules.user.api.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Regra de acesso usada nos {@code @PreAuthorize} de {@code UserController}
 * (SEC-03): a rota da própria conta só vale para o dono, identificado pelo
 * {@code sub} do token — o mesmo id do Keycloak que a rota recebe.
 */
@Component("userAccess")
public class UserAccess {

    public boolean isSelf(String userId, Authentication authentication) {
        return authentication instanceof JwtAuthenticationToken token
                && userId != null
                && userId.equals(token.getToken().getSubject());
    }
}
