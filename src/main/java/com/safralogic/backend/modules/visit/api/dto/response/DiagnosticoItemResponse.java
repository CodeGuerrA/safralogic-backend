package com.safralogic.backend.modules.visit.api.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Item de diagnóstico com dados desnormalizados do catálogo")
public record DiagnosticoItemResponse(

        @Schema(description = "ID do item no catálogo AgriLibrary", example = "42")
        Long agrilibraryId,

        @Schema(description = "Nome do item", example = "Lagarta-do-cartucho")
        String nome,

        @Schema(description = "Tipo do item", example = "PEST")
        String tipo,

        @Schema(description = "Nível de incidência", example = "ALTO")
        String nivel
) {}
