package com.safralogic.backend.modules.reports.api.controller;

import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Nome de exibição vindo do próprio token — sem consulta extra. Cai para o
 * subject só para nunca gravar nulo; nesse caso a tela mostra o id, que é
 * feio mas honesto, em vez de um nome inventado.
 */
final class JwtDisplayName {

    private JwtDisplayName() {
    }

    static String of(Jwt jwt) {
        String name = jwt.getClaimAsString("name");
        if (name != null && !name.isBlank()) {
            return name;
        }
        String username = jwt.getClaimAsString("preferred_username");
        return (username != null && !username.isBlank()) ? username : jwt.getSubject();
    }
}
