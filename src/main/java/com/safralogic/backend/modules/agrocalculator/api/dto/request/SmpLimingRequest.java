package com.safralogic.backend.modules.agrocalculator.api.dto.request;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.dto.SmpLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.TargetPh;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Calagem pelo índice SMP — método oficial do RS e de SC")
public record SmpLimingRequest(

        @Schema(description = "Índice SMP do laudo", example = "5.7") @NotNull(message = "O índice SMP é obrigatório") @DecimalMin(value = "3.0", message = "Índice SMP fora da faixa possível") @DecimalMax(value = "8.0", message = "Índice SMP fora da faixa possível") BigDecimal smpIndex,

        @Schema(description = "pH em água desejado, conforme a cultura", example = "PH_6_0") @NotNull(message = "O pH desejado é obrigatório") TargetPh targetPh,

        @Schema(description = "PRNT do calcário disponível, em %", example = "85") @NotNull(message = "O PRNT é obrigatório") @DecimalMin(value = "0.0", inclusive = false, message = "O PRNT deve ser maior que zero") BigDecimal limestonePrnt,

        @Schema(description = "Área a corrigir, em hectares (opcional)", example = "50", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @DecimalMin(value = "0.0", inclusive = false, message = "A área deve ser maior que zero") BigDecimal areaHectares,

        @Schema(description = "Modo de aplicação (opcional): profundidade e superfície coberta", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Valid LimeApplicationRequest application,

        @Schema(description = "UF da propriedade, para o aviso de região (opcional)", example = "RS", requiredMode = Schema.RequiredMode.NOT_REQUIRED) String stateUf,

        @Schema(description = "Matéria orgânica, em % (opcional): com o Al e SMP acima de 6,3, dá a dose de solo pouco tamponado", example = "1.5", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @DecimalMin(value = "0.0", message = "A matéria orgânica não pode ser negativa") @DecimalMax(value = "100.0", message = "A matéria orgânica vai até 100%") BigDecimal organicMatterPercent,

        @Schema(description = "Al trocável na unidade do laudo (opcional)", example = "0.4", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @DecimalMin(value = "0.0", message = "O Al trocável não pode ser negativo") BigDecimal aluminum,

        @Schema(description = "Unidade do Al; ausente vale cmolc/dm3", example = "CMOLC_DM3", requiredMode = Schema.RequiredMode.NOT_REQUIRED) CationUnit aluminumUnit,

        @Schema(description = "Preço do calcário para o custo da correção (opcional)", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Valid ProductPriceRequest price) {

    public SmpLimingDomainRequest toDomain() {
        return new SmpLimingDomainRequest(smpIndex, targetPh, limestonePrnt, areaHectares,
                LimeApplicationRequest.toDomain(application), organicMatterPercent, aluminum, aluminumUnit,
                ProductPriceRequest.toDomain(price));
    }
}
