package com.safralogic.backend.modules.agrocalculator.api.dto.request;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.dto.AluminumCalciumMagnesiumLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ClayUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.LimingCrop;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Calagem pela neutralização do Al e elevação de Ca+Mg — método de Minas Gerais (5ª Aproximação)")
public record AluminumCalciumMagnesiumLimingRequest(

        @Schema(description = "Teores da análise de solo; o alumínio trocável é obrigatório neste método") @NotNull(message = "Os dados da análise de solo são obrigatórios") @Valid SoilSampleRequest sample,

        @Schema(description = "Teor de argila na unidade do laudo — estima o Y quando o P-remanescente não é informado", example = "60", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @DecimalMin(value = "0.0", message = "O teor de argila não pode ser negativo") BigDecimal clayContent,

        @Schema(description = "Unidade do teor de argila (PERCENT ou G_KG); sem ela, %", example = "PERCENT", requiredMode = Schema.RequiredMode.NOT_REQUIRED) ClayUnit clayUnit,

        @Schema(description = "P-remanescente, em mg/L — estima o Y e tem preferência sobre a argila", example = "9.4", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @DecimalMin(value = "0.0", message = "O P-remanescente deve estar entre 0 e 60 mg/L") @DecimalMax(value = "60.0", message = "O P-remanescente deve estar entre 0 e 60 mg/L") BigDecimal remainingPhosphorus,

        @Schema(description = "Saturação por Al máxima tolerada pela cultura (mt), em %; sem ele vale o da cultura do Quadro 8.1", example = "25", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @DecimalMin(value = "0.0", message = "A saturação por alumínio tolerada deve estar entre 0 e 100 %") @DecimalMax(value = "100.0", message = "A saturação por alumínio tolerada deve estar entre 0 e 100 %") BigDecimal maxAluminumSaturation,

        @Schema(description = "Ca+Mg exigido pela cultura (X), em cmolc/dm3; sem ele vale o da cultura do Quadro 8.1", example = "3.5", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @DecimalMin(value = "0.0", inclusive = false, message = "O Ca+Mg exigido deve ser maior que zero") @DecimalMax(value = "5.0", message = "O Ca+Mg exigido deve ser no máximo 5 cmolc/dm³") BigDecimal requiredCalciumMagnesium,

        @Schema(description = "PRNT do calcário, em %", example = "100") @NotNull(message = "O PRNT do calcário é obrigatório") @DecimalMin(value = "0.0", inclusive = false, message = "O PRNT do calcário deve ser maior que zero") BigDecimal limestonePrnt,

        @Schema(description = "Área a corrigir, em hectares (opcional)", example = "50", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @DecimalMin(value = "0.0", inclusive = false, message = "A área deve ser maior que zero") BigDecimal areaHectares,

        @Schema(description = "Modo de aplicação (opcional): profundidade e superfície coberta", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Valid LimeApplicationRequest application,

        @Schema(description = "Cultura do Quadro 8.1 (opcional): preenche o mt e o X não informados e traz o limite de dose e a observação do manual. Códigos em GET /liming-crops", example = "COFFEE", requiredMode = Schema.RequiredMode.NOT_REQUIRED) LimingCrop crop,

        @Schema(description = "UF da propriedade, para o aviso de região (opcional)", example = "MG", requiredMode = Schema.RequiredMode.NOT_REQUIRED) String stateUf,

        @Schema(description = "Preço do calcário para o custo da correção (opcional)", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Valid ProductPriceRequest price) {

    public AluminumCalciumMagnesiumLimingDomainRequest toDomain() {
        return new AluminumCalciumMagnesiumLimingDomainRequest(
                sample.toDomain(), (clayUnit == null ? ClayUnit.PERCENT : clayUnit).toPercent(clayContent), remainingPhosphorus, maxAluminumSaturation,
                requiredCalciumMagnesium, limestonePrnt, areaHectares,
                LimeApplicationRequest.toDomain(application), crop, ProductPriceRequest.toDomain(price));
    }
}
