package com.safralogic.backend.modules.user.domain.dto;

import java.time.Instant;

/**
 * Troca de e-mail pedida e ainda não confirmada. O e-mail antigo continua valendo até a
 * confirmação. Guarda só o hash dos dois links (confirmar e cancelar), nunca o texto deles.
 *
 * @param userId      ID do usuário no provedor de identidade
 * @param newEmail    endereço novo, já normalizado
 * @param confirmHash hash (SHA-256) do token enviado ao endereço novo
 * @param cancelHash  hash (SHA-256) do token enviado ao endereço antigo
 * @param expiresAt   instante em que os dois links deixam de valer
 */
public record PendingEmailChange(
        String userId,
        String newEmail,
        String confirmHash,
        String cancelHash,
        Instant expiresAt) {
}
