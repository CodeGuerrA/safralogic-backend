package com.safralogic.backend.modules.visit.api.dto.request;

import java.time.OffsetDateTime;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Corpo opcional da finalização da visita")
public record FinalizeVisitRequest(

        @Schema(description = "Instante em que a visita terminou, no relógio do aparelho (ISO-8601 com fuso). Vira a hora de término; mais de 24 h no futuro é recusado (422). Sem ele vale a hora do envio.", example = "2026-11-03T10:40:00-03:00")
        OffsetDateTime finishedAt
) {}
