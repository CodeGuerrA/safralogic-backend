package com.safralogic.backend.modules.user.infrastructure.external.email.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Endereço do portal web usado nos links dos e-mails (confirmar e cancelar a troca de e-mail).
 *
 * @param baseUrl endereço do portal, sem barra no fim (ex.: https://app.exemplo.com)
 */
@ConfigurationProperties(prefix = "app.web")
public record WebLinksProperties(String baseUrl) {

    public String link(String path, String token) {
        String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        return base + path + "?token=" + token;
    }
}
