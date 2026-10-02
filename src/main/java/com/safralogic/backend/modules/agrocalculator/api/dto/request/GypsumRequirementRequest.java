package com.safralogic.backend.modules.agrocalculator.api.dto.request;

import java.math.BigDecimal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import com.safralogic.backend.modules.agrocalculator.domain.dto.GypsumRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ClayUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CropCycleType;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Dados para o cálculo da necessidade de gesso agrícola")
public record GypsumRequirementRequest(

        @Schema(description = "Teor de argila das amostras de subsuperfície (a CT 32 pede a argila junto das de 20-40 cm)", example = "35") @NotNull(message = "O teor de argila é obrigatório") @DecimalMin(value = "0.0", message = "O teor de argila não pode ser negativo") BigDecimal clayContent,

        @Schema(description = "Unidade do teor de argila", example = "PERCENT") @NotNull(message = "A unidade do teor de argila é obrigatória") ClayUnit clayUnit,

        @Schema(description = "Ciclo da cultura: define o fator da fórmula (50 para anuais, 75 para perenes)", example = "ANNUAL") @NotNull(message = "O ciclo da cultura é obrigatório") CropCycleType cropCycleType,

        @Schema(description = "Saturação por alumínio da camada subsuperficial, em % (opcional)", example = "25", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @DecimalMin(value = "0.0", message = "A saturação por alumínio deve estar entre 0 e 100") @DecimalMax(value = "100.0", message = "A saturação por alumínio deve estar entre 0 e 100") BigDecimal subsurfaceAluminumSaturation,

        @Schema(description = "Cálcio da camada subsuperficial (opcional)", example = "0.3", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @DecimalMin(value = "0.0", message = "O teor de cálcio não pode ser negativo") BigDecimal subsurfaceCalcium,

        @Schema(description = "Unidade do cálcio subsuperficial", example = "CMOLC_DM3", requiredMode = Schema.RequiredMode.NOT_REQUIRED) CationUnit calciumUnit,

        @Schema(description = "Área a corrigir, em hectares (opcional)", example = "120.5", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @DecimalMin(value = "0.0", inclusive = false, message = "A área deve ser maior que zero") BigDecimal areaHectares,

        @Schema(description = "UF da propriedade, para o aviso de região (opcional)", example = "GO", requiredMode = Schema.RequiredMode.NOT_REQUIRED) String stateUf,

        @Schema(description = "Preço do gesso para o custo da correção (opcional)", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Valid ProductPriceRequest price) {

    public GypsumRequirementDomainRequest toDomain() {
        return new GypsumRequirementDomainRequest(
                clayContent, clayUnit, cropCycleType,
                subsurfaceAluminumSaturation, subsurfaceCalcium, calciumUnit, areaHectares,
                ProductPriceRequest.toDomain(price));
    }
}
