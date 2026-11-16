package com.safralogic.backend.modules.user.api.dto.response;

import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A troca de e-mail que aguarda confirmação nos dois endereços. O e-mail atual da conta continua o mesmo
 * até lá.
 */
public record PendingEmailChangeResponse(
        @Schema(description = "Endereço novo, aguardando confirmação", example = "joao@email.com")
        String pendingEmail,

        @Schema(description = "Instante em que os links enviados perdem a validade (UTC)")
        Instant expiresAt,

        @Schema(description = "O dono do endereço novo já confirmou")
        boolean newAddressConfirmed,

        @Schema(description = "O dono do endereço atual já confirmou")
        boolean currentAddressConfirmed
) {

    public static PendingEmailChangeResponse from(com.safralogic.backend.modules.user.domain.dto.PendingEmailChange pending) {
        return new PendingEmailChangeResponse(pending.newEmail(), pending.expiresAt(), pending.newConfirmed(),
                pending.currentConfirmed());
    }
}
