package com.safralogic.backend.modules.visit.api.dto.request;

import java.time.LocalDate;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Dados para criação de uma visita técnica")
public record CreateVisitRequest(

        @NotBlank
        @Schema(description = "Título da visita", example = "Monitoramento de Pragas - V4")
        String title,

        @NotNull
        @Schema(description = "Data da visita", example = "2026-03-19")
        LocalDate date,

        @Schema(description = "Diagnóstico geral da situação")
        String diagnostico,

        @Schema(description = "Atividades realizadas na visita")
        String atividades,

        @Schema(description = "Recomendações técnicas e próximas etapas")
        String proximasEtapas,

        @Schema(description = "Itens diagnósticos observados na visita (praga/doença + severidade)")
        List<DiagnosticItemRequest> diagnosticItems
) {}
