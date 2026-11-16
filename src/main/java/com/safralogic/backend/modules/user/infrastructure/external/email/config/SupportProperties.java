package com.safralogic.backend.modules.user.infrastructure.external.email.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Contato do suporte citado nos e-mails de segurança (troca de e-mail concluída). Opcional: sem
 * SUPPORT_EMAIL o e-mail manda "falar com o suporte do SafraLogic", sem endereço.
 *
 * @param email endereço do suporte, ou vazio
 */
@ConfigurationProperties(prefix = "app.support")
public record SupportProperties(String email) {

    public String emailOrEmpty() {
        return email == null ? "" : email.trim();
    }
}
