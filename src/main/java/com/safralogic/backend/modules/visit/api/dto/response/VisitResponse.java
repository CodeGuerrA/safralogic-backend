package com.safralogic.backend.modules.visit.api.dto.response;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;

import com.safralogic.backend.shared.sync.Versioned;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Dados de uma visita técnica")
public record VisitResponse(

        @Schema(description = "ID da visita", example = "1") Long id,
        @Schema(description = "ID do talhão", example = "5") Long fieldId,
        @Schema(description = "ID do ciclo", example = "10") Long cycleId,
        @Schema(description = "Título da visita") String title,
        @Schema(description = "Data da visita") LocalDate date,
        @Schema(description = "Hora de início (automático)") LocalTime horaInicio,
        @Schema(description = "Data de término (null enquanto OPEN)", nullable = true) LocalDate dataFim,
        @Schema(description = "Hora de término (null enquanto OPEN)", nullable = true) LocalTime horaFim,
        @Schema(description = "Diagnóstico geral") String diagnostico,
        @Schema(description = "Atividades realizadas") String atividades,
        @Schema(description = "Próximas etapas recomendadas") String proximasEtapas,
        @Schema(description = "URLs das fotos armazenadas no MinIO") List<String> fotos,
        @Schema(description = "UUID do agrônomo responsável") String usuarioId,
        @Schema(description = "Status da visita") VisitStatus status,
        @Schema(description = "Itens diagnósticos vinculados à visita") Set<DiagnosticItemResponse> diagnosticItems,
        @Schema(description = "Data de criação") LocalDateTime createdAt,
        @Schema(description = "Data de atualização") LocalDateTime updatedAt
) implements Versioned {}
