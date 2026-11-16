package com.safralogic.backend.modules.operation.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Corpo da finalização: o relato do que foi feito, obrigatório para guardar o histórico da safra.
 *
 * <p>
 * O web novo manda o corpo. O web antigo e o app do celular chamam {@code PUT /operations/{id}/finalize} sem corpo:
 * o controller aceita a ausência do corpo inteiro (cliente antigo) e finaliza sem relato, mas corpo presente exige
 * o relato.
 */
@Schema(description = "Relato do que foi feito na operação")
public record FinalizeOperationRequest(

        @Schema(description = "O que foi feito (obrigatório, até 2000 caracteres)", example = "Aplicado 2 L/ha em todo o talhão, sem vento.", requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 2000) @NotBlank(message = "Informe o que foi feito para finalizar a operação") @Size(max = 2000, message = "O relato do que foi feito aceita até 2000 caracteres") String completionNotes) {
}
