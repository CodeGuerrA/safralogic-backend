package com.safralogic.backend.modules.user.api.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

/** O que o link de confirmação fez: marcou um dos endereços ou concluiu a troca. */
public record EmailChangeConfirmationResponse(
        @Schema(description = "COMPLETED: os dois endereços confirmaram e o e-mail mudou. WAITING_OTHER_ADDRESS: falta o outro endereço.",
                allowableValues = {"COMPLETED", "WAITING_OTHER_ADDRESS"})
        String status,

        @Schema(description = "Só em COMPLETED: falso se as sessões da conta não puderam ser encerradas (a pessoa deve sair nos outros aparelhos)")
        boolean sessionsEnded
) {
}
