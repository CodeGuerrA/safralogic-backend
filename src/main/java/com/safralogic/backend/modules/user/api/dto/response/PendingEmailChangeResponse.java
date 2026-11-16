package com.safralogic.backend.modules.user.api.dto.response;

import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

/** A troca de e-mail que aguarda confirmação. O e-mail atual da conta continua o mesmo até lá. */
public record PendingEmailChangeResponse(
        @Schema(description = "Endereço novo, aguardando confirmação", example = "joao@email.com")
        String pendingEmail,

        @Schema(description = "Instante em que o link enviado perde a validade (UTC)")
        Instant expiresAt
) {
}
