package com.safralogic.backend.modules.user.infrastructure.external.email.config;

import java.util.Locale;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

/**
 * Fora do perfil {@code dev}, o portal dos links de e-mail tem de ser https: o link carrega o token de
 * uso único, e em http ele trafegaria em texto puro. Falha na subida, não no primeiro e-mail enviado.
 */
@Slf4j
@Component
@Profile("!dev")
public class WebLinksHttpsGuard {

    public WebLinksHttpsGuard(WebLinksProperties properties) {
        if (!properties.baseUrl().toLowerCase(Locale.ROOT).startsWith("https://")) {
            throw new IllegalStateException(
                    "WEB_BASE_URL precisa ser https fora do perfil dev (os links de e-mail carregam token)");
        }
        log.info("Endereço do portal para os links de e-mail conferido: https");
    }
}
