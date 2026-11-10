package com.safralogic.backend.modules.visit.api.dto.request;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Dados para atualização de uma visita técnica (full update)")
public record UpdateVisitRequest(

                @NotBlank(message = "O título é obrigatório") @Size(max = 255, message = "O título deve ter no máximo 255 caracteres") @Schema(description = "Novo título da visita") String title,

                @NotBlank(message = "O diagnóstico é obrigatório") @Schema(description = "Diagnóstico geral atualizado") String diagnostico,

                @NotBlank(message = "As atividades são obrigatórias") @Schema(description = "Atividades realizadas") String atividades,

                @NotBlank(message = "As recomendações técnicas são obrigatórias") @Schema(description = "Recomendações técnicas atualizadas") String proximasEtapas,

                @Schema(description = "Itens diagnósticos observados na visita (praga/doença + severidade)") List<DiagnosticItemRequest> diagnosticItems,

                @Schema(description = "ObjectKeys das fotos que permanecem na visita (fotos ausentes serão removidas do MinIO)") List<String> fotos) {
}
