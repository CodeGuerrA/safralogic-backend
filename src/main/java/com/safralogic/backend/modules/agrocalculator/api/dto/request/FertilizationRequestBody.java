package com.safralogic.backend.modules.agrocalculator.api.dto.request;

import java.math.BigDecimal;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.enums.CroppingOrder;
import com.safralogic.backend.modules.agrocalculator.domain.enums.PreviousCrop;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "O que o agrônomo informa para a adubação de soja ou milho da camada")
public record FertilizationRequestBody(
        @Schema(description = "Produtividade esperada, em t/ha", example = "3.5")
        @NotNull @DecimalMin(value = "0.1") @DecimalMax(value = "30") BigDecimal expectedYield,
        @Schema(description = "Cultivo depois da análise de solo (RS e SC): FIRST ou SECOND; sem valor, o 1º", example = "FIRST")
        CroppingOrder croppingOrder,
        @Schema(description = "Cultura antecedente do milho: LEGUME, MIXED_OR_FALLOW ou GRASS", example = "LEGUME")
        PreviousCrop previousCrop,
        @Schema(description = "Até 3 últimos cultivos, para o N do milho no Cerrado")
        @Valid @Size(max = 3) List<CropHistoryItem> cropHistory) {

    public record CropHistoryItem(
            @Schema(example = "LEGUME") @NotNull PreviousCrop type,
            @Schema(description = "Sacos de 60 kg por hectare", example = "65")
            @NotNull @DecimalMin(value = "0") @DecimalMax(value = "400") BigDecimal sacksPerHectare,
            @Schema(description = "Há quantos anos: 1, 2 ou 3", example = "1") @NotNull @Min(1) @Max(3) Integer yearsAgo) {
    }
}
