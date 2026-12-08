package com.safralogic.backend.modules.ai.api.dto.request;

import com.safralogic.backend.modules.ai.domain.model.ActionInput;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Corpo opcional do confirmar: o que a pessoa digitou no próprio cartão. Só o documento entra; tipo, dono e dados da
 * ação já estão guardados no servidor e nada do corpo os muda.
 */
@Schema(description = "O que a pessoa digitou no cartão de Confirmar. Mande só quando o cartão pedir (requiredInput).")
public record ConfirmActionRequest(
        @Schema(description = "CPF (11 dígitos) ou CNPJ (14 dígitos), com ou sem pontuação, quando requiredInput = DOCUMENT. "
                + "Vai direto ao servidor, sem passar pelo modelo.", nullable = true, example = "529.982.247-25") String document) {

    /** O confirmar sem corpo vira o clique sem nada digitado. */
    public static ActionInput toInput(ConfirmActionRequest body) {
        return body == null ? ActionInput.NONE : new ActionInput(body.document());
    }

    /** Sem o número: o toString padrão do record levaria o documento a qualquer log que imprimisse o corpo. */
    @Override
    public String toString() {
        return "ConfirmActionRequest[document=" + (document == null ? "ausente" : "informado") + "]";
    }
}
