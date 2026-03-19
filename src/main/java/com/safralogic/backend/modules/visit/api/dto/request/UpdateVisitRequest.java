package com.safralogic.backend.modules.visit.api.dto.request;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Dados para atualização de uma visita técnica (partial update)")
public record UpdateVisitRequest(

        @Schema(description = "Novo título da visita")
        String title,

        @Schema(description = "Diagnóstico geral atualizado")
        String diagnostico,

        @Schema(description = "Atividades realizadas")
        String atividades,

        @Schema(description = "Lista atualizada de diagnósticos")
        List<DiagnosticoItemRequest> diagnosticos,

        @Schema(description = "Recomendações técnicas atualizadas")
        String proximasEtapas
) {}
