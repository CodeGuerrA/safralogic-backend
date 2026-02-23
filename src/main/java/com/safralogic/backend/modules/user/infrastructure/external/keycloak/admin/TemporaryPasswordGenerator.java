package com.safralogic.backend.modules.user.infrastructure.external.keycloak.admin;

import java.util.UUID;

import org.springframework.stereotype.Component;

/**
 * Gerador de senhas temporarias para usuarios do Keycloak.
 * Gera senhas alfanumericas de 12 caracteres baseadas em UUID.
 */
@Component
public class TemporaryPasswordGenerator {

    private static final int PASSWORD_LENGTH = 12;

    public String generate() {
        return UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, PASSWORD_LENGTH);
    }
}
