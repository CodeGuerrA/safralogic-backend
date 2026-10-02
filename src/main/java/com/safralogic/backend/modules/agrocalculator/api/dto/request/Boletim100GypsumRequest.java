package com.safralogic.backend.modules.agrocalculator.api.dto.request;

import java.math.BigDecimal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import com.safralogic.backend.modules.agrocalculator.domain.dto.Boletim100GypsumDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.enums.Boletim100GypsumCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ClayUnit;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Dados para o gesso agrícola pelo Boletim 100 (IAC, São Paulo)")
public record Boletim100GypsumRequest(

        @Schema(description = "Teor de argila da amostra de 20-40 cm", example = "600") @NotNull(message = "O teor de argila é obrigatório") @DecimalMin(value = "0.0", message = "O teor de argila não pode ser negativo") BigDecimal clayContent,

        @Schema(description = "Unidade do teor de argila (o Boletim 100 escreve a fórmula em g/kg)", example = "G_KG") @NotNull(message = "A unidade do teor de argila é obrigatória") ClayUnit clayUnit,

        @Schema(description = "Cultura: define o limite de saturação por alumínio (40% no critério geral e na cana, 50% no café e na alfafa); ausente vale o critério geral", example = "COFFEE", requiredMode = Schema.RequiredMode.NOT_REQUIRED) Boletim100GypsumCrop crop,

        @Schema(description = "Saturação por alumínio da camada de 20-40 cm, em % (opcional)", example = "45", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @DecimalMin(value = "0.0", message = "A saturação por alumínio deve estar entre 0 e 100") @DecimalMax(value = "100.0", message = "A saturação por alumínio deve estar entre 0 e 100") BigDecimal subsurfaceAluminumSaturation,

        @Schema(description = "Cálcio da camada de 20-40 cm (opcional)", example = "3", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @DecimalMin(value = "0.0", message = "O teor de cálcio não pode ser negativo") BigDecimal subsurfaceCalcium,

        @Schema(description = "Unidade do cálcio subsuperficial; ausente vale cmolc/dm3", example = "MMOLC_DM3", requiredMode = Schema.RequiredMode.NOT_REQUIRED) CationUnit calciumUnit,

        @Schema(description = "Área a corrigir, em hectares (opcional)", example = "120.5", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @DecimalMin(value = "0.0", inclusive = false, message = "A área deve ser maior que zero") BigDecimal areaHectares,

        @Schema(description = "UF da propriedade, para o aviso de região (opcional)", example = "SP", requiredMode = Schema.RequiredMode.NOT_REQUIRED) String stateUf,

        @Schema(description = "Preço do gesso para o custo da correção (opcional)", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Valid ProductPriceRequest price) {

    public Boletim100GypsumDomainRequest toDomain() {
        return new Boletim100GypsumDomainRequest(clayContent, clayUnit, crop, subsurfaceAluminumSaturation,
                subsurfaceCalcium, calciumUnit, areaHectares, ProductPriceRequest.toDomain(price));
    }
}
