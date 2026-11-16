package com.safralogic.backend.modules.user.infrastructure.external.email.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;

/**
 * Endereço do portal web usado nos links dos e-mails (confirmar e cancelar a troca de e-mail).
 * Sem padrão no application.properties: um endereço de desenvolvimento como padrão iria junto para
 * o servidor, e o link do e-mail apontaria para fora do portal (secure-defaults, itens 3 e 4). Sem a
 * variável WEB_BASE_URL a aplicação não sobe; fora do perfil {@code dev}, o endereço também precisa
 * ser https (ver {@link WebLinksHttpsGuard}).
 *
 * @param baseUrl endereço do portal, sem barra no fim (ex.: https://app.exemplo.com)
 */
@Validated
@ConfigurationProperties(prefix = "app.web")
public record WebLinksProperties(@NotBlank(message = "Defina WEB_BASE_URL com o endereço público do portal") String baseUrl) {

    public String link(String path, String token) {
        String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        return base + path + "?token=" + token;
    }
}
