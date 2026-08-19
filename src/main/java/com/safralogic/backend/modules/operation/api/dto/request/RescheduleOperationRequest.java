package com.safralogic.backend.modules.operation.api.dto.request;

import java.time.LocalDate;
import java.time.LocalTime;

import com.fasterxml.jackson.annotation.JsonFormat;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * Corpo do reagendamento: só data e hora.
 *
 * <p>
 * Separado do {@code UpdateOperationRequest} de propósito. Arrastar a operação
 * no calendário muda apenas quando ela acontece, e mandar isso pelo PUT
 * obrigaria o cliente a reenviar o objeto inteiro — qualquer campo esquecido no
 * caminho seria apagado. Aqui o que não está no corpo não pode ser perdido.
 */
@Schema(description = "Nova data e hora de uma operação já existente")
public record RescheduleOperationRequest(

        @Schema(description = "Nova data da operação", example = "2026-08-20", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull(message = "A nova data é obrigatória") @JsonFormat(pattern = "yyyy-MM-dd") LocalDate date,

        @Schema(description = "Novo horário da operação", example = "07:30:00", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull(message = "O novo horário é obrigatório") @JsonFormat(pattern = "HH:mm:ss") LocalTime time) {
}
