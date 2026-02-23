package com.safralogic.backend.modules.user.infrastructure.external.email.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propriedades do remetente de email, mapeadas do
 * {@code application.properties}.
 *
 * <p>
 * Mapeia o prefixo {@code spring.mail} para obter o email do remetente (from).
 * O campo {@code username} corresponde a {@code spring.mail.username} no
 * properties,
 * que e usado como endereco "De" em todos os emails enviados pelo sistema.
 * </p>
 *
 * @param username email do remetente (ex: noreply@safralogic.com)
 *
 * @see EmailSenderService
 */
@ConfigurationProperties(prefix = "spring.mail")
public record EmailSenderProperties(
                String username) {
}
