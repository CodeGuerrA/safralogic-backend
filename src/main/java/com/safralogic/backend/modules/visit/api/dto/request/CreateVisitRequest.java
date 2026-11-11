package com.safralogic.backend.modules.visit.api.dto.request;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Dados para criação de uma visita técnica")
public record CreateVisitRequest(

        @NotBlank
        @Size(max = 255, message = "O título deve ter no máximo 255 caracteres")
        @Schema(description = "Título da visita", example = "Monitoramento de Pragas - V4")
        String title,

        @NotNull
        @Schema(description = "Data da visita", example = "2026-03-19")
        LocalDate date,

        @Schema(description = "Diagnóstico geral da situação")
        @JsonProperty("diagnostico")
        String diagnosis,

        @Schema(description = "Atividades realizadas na visita")
        @JsonProperty("atividades")
        String activities,

        @Schema(description = "Recomendações técnicas e próximas etapas")
        @JsonProperty("proximasEtapas")
        String nextSteps,

        @Schema(description = "Itens diagnósticos observados na visita (praga/doença + severidade)")
        List<DiagnosticItemRequest> diagnosticItems,

        @Schema(description = "Identificador de envio gerado pelo cliente (UUID), opcional. Reenviar o mesmo valor não cria outra visita: a resposta é 200 com a visita já criada. Vale por usuário.", example = "0b9d2c1e-6f64-4a53-8d1b-2a1f3c4d5e6f", nullable = true)
        UUID clientRequestId,

        @Schema(description = "Safra (ciclo) em que a visita foi feita, opcional. Precisa ser do talhão e do usuário e a data da visita precisa caber no período dela. Sem ele vale a safra ativa do talhão.", example = "10")
        Long cycleId,

        @Schema(description = "Instante em que a visita começou, no relógio do aparelho (ISO-8601 com fuso), opcional. Vira a hora de início; mais de 24 h no futuro é recusado (422). Sem ele vale a hora do envio.", example = "2026-11-03T08:15:00-03:00")
        OffsetDateTime startedAt
) {

    /** Forma anterior (sem safra nem hora do campo): clientes que não conhecem os campos novos. */
    public CreateVisitRequest(String title, LocalDate date, String diagnosis, String activities,
            String nextSteps, List<DiagnosticItemRequest> diagnosticItems, UUID clientRequestId) {
        this(title, date, diagnosis, activities, nextSteps, diagnosticItems, clientRequestId, null, null);
    }
}
