package com.safralogic.backend.modules.visit.api.dto.response;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;

import com.safralogic.backend.shared.sync.Versioned;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Dados de uma visita técnica")
public record VisitResponse(

        @Schema(description = "ID da visita", example = "1") Long id,
        @Schema(description = "ID do talhão", example = "5") Long fieldId,
        @Schema(description = "ID do ciclo", example = "10") Long cycleId,
        @Schema(description = "Título da visita") String title,
        @Schema(description = "Data da visita") LocalDate date,
        @Schema(description = "Hora de início (automático)") @JsonProperty("horaInicio") LocalTime startTime,
        @Schema(description = "Data de término (null enquanto OPEN)", nullable = true) @JsonProperty("dataFim") LocalDate endDate,
        @Schema(description = "Hora de término (null enquanto OPEN)", nullable = true) @JsonProperty("horaFim") LocalTime endTime,
        @Schema(description = "Diagnóstico geral") @JsonProperty("diagnostico") String diagnosis,
        @Schema(description = "Atividades realizadas") @JsonProperty("atividades") String activities,
        @Schema(description = "Próximas etapas recomendadas") @JsonProperty("proximasEtapas") String nextSteps,
        @Schema(description = "URLs das fotos armazenadas no MinIO") @JsonProperty("fotos") List<String> photos,
        @Schema(description = "UUID do agrônomo responsável") @JsonProperty("usuarioId") String userId,
        @Schema(description = "Status da visita") VisitStatus status,
        @Schema(description = "Itens diagnósticos vinculados à visita") Set<DiagnosticItemResponse> diagnosticItems,
        @Schema(description = "Data de criação") LocalDateTime createdAt,
        @Schema(description = "Data de atualização") LocalDateTime updatedAt
) implements Versioned {}
