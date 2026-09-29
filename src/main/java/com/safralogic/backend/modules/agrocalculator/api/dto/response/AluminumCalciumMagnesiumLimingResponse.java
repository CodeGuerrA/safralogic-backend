package com.safralogic.backend.modules.agrocalculator.api.dto.response;

import java.math.BigDecimal;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;
import com.safralogic.backend.modules.agrocalculator.domain.model.AluminumCalciumMagnesiumLiming;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Dose de calcário pela neutralização do Al e elevação de Ca+Mg")
public record AluminumCalciumMagnesiumLimingResponse(

        @Schema(description = "Capacidade-tampão da acidez (Y), em t/ha por cmolc/dm3 de Al", example = "3.00") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal bufferCapacity,
        @Schema(description = "De onde saiu o Y: REMAINING_PHOSPHORUS ou CLAY", example = "CLAY") String bufferCapacitySource,
        @Schema(description = "CTC efetiva (t = SB + Al), em cmolc/dm3", example = "1.01") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal effectiveCec,
        @Schema(description = "Saturação por Al máxima tolerada (mt) usada na conta, em %", example = "25") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal maxAluminumSaturation,
        @Schema(description = "Ca+Mg exigido (X) usado na conta, em cmolc/dm3", example = "3.5") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal requiredCalciumMagnesium,
        @Schema(description = "Correção da acidez (CA), em t/ha de PRNT 100%", example = "1.64") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal acidityCorrectionTons,
        @Schema(description = "Correção da deficiência de Ca e Mg (CD), em t/ha de PRNT 100%", example = "3.30") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal deficiencyCorrectionTons,
        @Schema(description = "Necessidade de calagem (NC = CA + CD), em t/ha de PRNT 100%", example = "4.94") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal requirementTons,
        @Schema(description = "PRNT informado, em %", example = "100") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal limestonePrnt,
        @Schema(description = "Fator de correção do PRNT (f = 100/PRNT)", example = "1.00") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal correctionFactor,
        @Schema(description = "NC corrigida pelo PRNT (0-20 cm, área total), em t/ha", example = "4.94") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal referenceDosePerHectareTons,
        @Schema(description = "Modo de aplicação e fatores de ajuste") LimeApplicationResponse application,
        @Schema(description = "Quantidade a aplicar, ajustada pela profundidade e pela superfície, em t/ha", example = "4.94") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal dosePerHectareTons,
        @Schema(description = "Total para a área informada, em toneladas; ausente sem área") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal totalTons,
        @Schema(description = "Cultura do Quadro 8.1, quando escolhida; ausente caso contrário") LimingCropResponse crop,
        @Schema(description = "Observação do manual para a cultura e aviso de dose acima do limite por aplicação; vazio quando não há") List<String> cropWarnings,
        @Schema(description = "Aviso quando o método não é um dos indicados para a região da propriedade") String regionWarning,
        @Schema(description = "Custo pela dose aplicada e o preço informado; ausente sem preço") CorrectionCostResponse cost,
        @Schema(description = "Fita de cálculo, na ordem da conta") List<CalculationStepResponse> steps,
        @Schema(description = "Método, fórmula, fonte e premissas") MethodReferenceResponse method) {

    public static AluminumCalciumMagnesiumLimingResponse from(AluminumCalciumMagnesiumLiming liming,
            SoilRegion region) {
        return new AluminumCalciumMagnesiumLimingResponse(
                liming.bufferCapacity(),
                liming.bufferCapacitySource().name(),
                liming.effectiveCec(),
                liming.maxAluminumSaturation(),
                liming.requiredCalciumMagnesium(),
                liming.acidityCorrectionTons(),
                liming.deficiencyCorrectionTons(),
                liming.requirementTons(),
                liming.limestonePrnt(),
                liming.correctionFactor(),
                liming.referenceDosePerHectareTons(),
                LimeApplicationResponse.from(liming.application()),
                liming.dosePerHectareTons(),
                liming.totalTons(),
                liming.crop() == null ? null : LimingCropResponse.from(liming.crop()),
                liming.cropWarnings(),
                region.methodWarning(liming.method()),
                CorrectionCostResponse.from(liming.cost()),
                CalculationStepResponse.from(liming.steps()),
                MethodReferenceResponse.from(liming.method()));
    }
}
