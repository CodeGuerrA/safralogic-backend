package com.safralogic.backend.modules.agrocalculator.api.dto.request;

import java.math.BigDecimal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import com.safralogic.backend.modules.agrocalculator.domain.dto.LimingRequirementDomainRequest;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Dados para o cálculo da necessidade de calagem pelo método da saturação por bases")
public record LimingRequirementRequest(

        @Schema(description = "Teores da análise de solo") @NotNull(message = "Os dados da análise de solo são obrigatórios") @Valid SoilSampleRequest sample,

        @Schema(description = "Saturação por bases desejada para a cultura (V2), em %", example = "70") @NotNull(message = "A saturação por bases desejada é obrigatória") @DecimalMin(value = "0.0", message = "A saturação por bases desejada deve estar entre 0 e 100") @DecimalMax(value = "100.0", message = "A saturação por bases desejada deve estar entre 0 e 100") BigDecimal targetBaseSaturation,

        @Schema(description = "PRNT do calcário, em %. Corretivos calcinados podem passar de 100", example = "85") @NotNull(message = "O PRNT do calcário é obrigatório") @DecimalMin(value = "0.0", inclusive = false, message = "O PRNT do calcário deve ser maior que zero") @DecimalMax(value = "200.0", message = "O PRNT do calcário deve ser no máximo 200") BigDecimal limestonePrnt,

        @Schema(description = "Área a corrigir, em hectares (opcional)", example = "120.5", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @DecimalMin(value = "0.0", inclusive = false, message = "A área deve ser maior que zero") BigDecimal areaHectares,

        @Schema(description = "Modo de aplicação (opcional): profundidade e superfície coberta", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Valid LimeApplicationRequest application,

        @Schema(description = "UF da propriedade, para o aviso de região (opcional)", example = "GO", requiredMode = Schema.RequiredMode.NOT_REQUIRED) String stateUf,

        @Schema(description = "Preço do calcário para o custo da correção (opcional)", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Valid ProductPriceRequest price) {

    public LimingRequirementDomainRequest toDomain() {
        return new LimingRequirementDomainRequest(
                sample.toDomain(), targetBaseSaturation, limestonePrnt, areaHectares,
                LimeApplicationRequest.toDomain(application), ProductPriceRequest.toDomain(price));
    }
}
