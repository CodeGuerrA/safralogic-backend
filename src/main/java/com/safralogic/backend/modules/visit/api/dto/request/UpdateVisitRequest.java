package com.safralogic.backend.modules.visit.api.dto.request;

import jakarta.validation.constraints.NotBlank;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Dados para atualização de uma visita técnica (full update)")
public record UpdateVisitRequest(

                @NotBlank(message = "O título é obrigatório") @Schema(description = "Novo título da visita") String title,

                @NotBlank(message = "O diagnóstico é obrigatório") @Schema(description = "Diagnóstico geral atualizado") String diagnostico,

                @NotBlank(message = "As atividades são obrigatórias") @Schema(description = "Atividades realizadas") String atividades,

                @NotBlank(message = "As recomendações técnicas são obrigatórias") @Schema(description = "Recomendações técnicas atualizadas") String proximasEtapas) {
}
