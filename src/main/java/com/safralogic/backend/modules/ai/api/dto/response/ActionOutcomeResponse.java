package com.safralogic.backend.modules.ai.api.dto.response;

import java.util.UUID;

import com.safralogic.backend.modules.ai.domain.enums.ActionStatus;
import com.safralogic.backend.modules.ai.domain.model.ActionOutcome;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Como terminou o clique em Confirmar, Cancelar ou Desfazer.")
public record ActionOutcomeResponse(
        @Schema(description = "SAVED (gravou), CANCELLED, UNDONE (desfez) ou FAILED (o sistema recusou)", example = "SAVED") ActionStatus status,
        @Schema(description = "Frase para mostrar à pessoa, em português", example = "Fazenda Esperança cadastrada.") String message,
        @Schema(description = "Caminho da tela do registro, para o botão de abrir; ausente quando não há", nullable = true, example = "/fazendas/12") String link,
        @Schema(description = "Id da ação que desfaz o que foi gravado (a volta expira como a proposta); ausente quando não há volta", nullable = true) UUID undoActionId) {

    public static ActionOutcomeResponse from(ActionOutcome outcome) {
        return new ActionOutcomeResponse(outcome.status(), outcome.message(), outcome.link(),
                outcome.undoActionId());
    }
}
