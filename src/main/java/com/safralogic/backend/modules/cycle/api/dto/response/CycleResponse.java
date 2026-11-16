package com.safralogic.backend.modules.cycle.api.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;

import com.safralogic.backend.shared.sync.Versioned;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resposta contendo os dados de um ciclo de cultura")
public record CycleResponse(

        @Schema(description = "ID do ciclo", example = "1") Long id,

        @Schema(description = "ID do talhão associado", example = "5") Long fieldId,

        @Schema(description = "Nome do ciclo", example = "Safra Soja 2025/26") String name,

        @Schema(description = "Cultura plantada neste ciclo", example = "Soja") String culture,

        @Schema(description = "Data de início do ciclo", example = "2025-10-01") LocalDate startDate,

        @Schema(description = "Data de encerramento/colheita (null enquanto ativo)", example = "2026-03-15",
                nullable = true) LocalDate endDate,

        @Schema(description = "Status do ciclo", example = "ACTIVE") CycleStatus status,

        @Schema(description = "Data de criação do registro") LocalDateTime createdAt,

        @Schema(description = "Data da última atualização do registro") LocalDateTime updatedAt,

        @Schema(description = "Sacas de 60 kg colhidas (romaneio); ausente antes da colheita", example = "500",
                nullable = true) BigDecimal harvestedBags,

        @Schema(description = "Área colhida em ha; ausente antes da colheita", example = "10.0000",
                nullable = true) BigDecimal harvestedAreaHectares,

        @Schema(description = "Preço da saca em R$; ausente quando não informado", example = "70.00",
                nullable = true) BigDecimal salePricePerBag,

        @Schema(description = "Preço esperado da saca em R$, informado antes da colheita; ausente quando não informado",
                example = "120.00", nullable = true) BigDecimal expectedSalePricePerBag
) implements Versioned {}
