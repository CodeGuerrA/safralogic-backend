package com.safralogic.backend.modules.cycle.api.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.safralogic.backend.modules.cycle.domain.enums.BreakEvenPriceSource;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resultado econômico da safra (Embrapa Soja, Circular Técnica 102). Cada número fica "
        + "ausente quando falta o dado de que ele depende; valores com 2 casas.")
public record CycleResultResponse(
        @Schema(description = "ID do ciclo", example = "1") Long cycleId,
        @Schema(description = "Nome do ciclo", example = "Safra Soja 2025/26") String name,
        @Schema(description = "Cultura", example = "Soja") String culture,
        @Schema(description = "Início", example = "2025-10-01") LocalDate startDate,
        @Schema(description = "Encerramento; ausente enquanto ativa", nullable = true) LocalDate endDate,
        @Schema(description = "Situação", example = "COMPLETED") CycleStatus status,
        @Schema(description = "Custo total das operações, R$", nullable = true, example = "15339.50") BigDecimal totalCost,
        @Schema(description = "Operações da safra sem custo informado", example = "0") long operationsWithoutCost,
        @Schema(description = "Área usada nas contas por hectare: a colhida ou, antes dela, a do talhão", nullable = true, example = "10") BigDecimal areaHectares,
        @Schema(description = "Sacas de 60 kg colhidas", nullable = true, example = "500") BigDecimal harvestedBags,
        @Schema(description = "Preço da saca, R$", nullable = true, example = "70.00") BigDecimal salePricePerBag,
        @Schema(description = "Custo por hectare, R$/ha", nullable = true, example = "1533.95") BigDecimal costPerHectare,
        @Schema(description = "Produtividade, sc/ha", nullable = true, example = "50.00") BigDecimal productivityBagsPerHectare,
        @Schema(description = "Custo de cada saca, R$/sc", nullable = true, example = "30.68") BigDecimal costPerBag,
        @Schema(description = "Receita bruta, R$", nullable = true, example = "35000.00") BigDecimal grossRevenue,
        @Schema(description = "Lucro operacional, R$", nullable = true, example = "19660.50") BigDecimal operationalProfit,
        @Schema(description = "Lucratividade, % da receita", nullable = true, example = "56.17") BigDecimal profitabilityPercent,
        @Schema(description = "Ponto de equilíbrio: produtividade com lucro zero, sc/ha", nullable = true, example = "21.91") BigDecimal breakEvenBagsPerHectare,
        @Schema(description = "Preço esperado da saca, R$, informado antes da colheita", nullable = true, example = "120.00") BigDecimal expectedSalePricePerBag,
        @Schema(description = "Preço que o ponto de equilíbrio usou: o da colheita (HARVEST) ou o esperado (EXPECTED); ausente quando não foi calculado", nullable = true, example = "EXPECTED") BreakEvenPriceSource breakEvenPriceSource) {
}
