package com.safralogic.backend.modules.agrocalculator.api.dto.response;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;
import com.safralogic.backend.modules.agrocalculator.domain.model.SmpLiming;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Dose de calcário pelo índice SMP")
public record SmpLimingResponse(

        @Schema(description = "Índice SMP informado", example = "5.7") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal smpIndex,
        @Schema(description = "pH em água desejado", example = "6,0") String targetPh,
        @Schema(description = "Dose da tabela, para calcário PRNT 100%", example = "4.8") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal tabulatedDoseTons,
        @Schema(description = "PRNT informado", example = "85") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal limestonePrnt,
        @Schema(description = "Fator de correção 100/PRNT", example = "1.18") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal correctionFactor,
        @Schema(description = "Dose tabelada corrigida pelo PRNT (0-20 cm, área total), em t/ha", example = "5.65") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal referenceDosePerHectareTons,
        @Schema(description = "Modo de aplicação e fatores de ajuste") LimeApplicationResponse application,
        @Schema(description = "Quantidade a aplicar, ajustada pela profundidade e pela superfície, em t/ha", example = "5.65") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal dosePerHectareTons,
        @Schema(description = "Total para a área, em toneladas") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal totalTons,
        @Schema(description = "Aviso quando o método não é o da região da propriedade") String regionWarning,
        @Schema(description = "Aviso de solo pouco tamponado (SMP acima de 6,3), quando se aplica") String lowBufferWarning,
        @Schema(description = "Regra do plantio direto (Tabela 5.3) quando a profundidade é menor que 20 cm") String noTillWarning,
        @Schema(description = "Fita de cálculo, na ordem da conta") List<CalculationStepResponse> steps,
        @Schema(description = "Método, fórmula, fonte e premissas") MethodReferenceResponse method) {

    public static SmpLimingResponse from(SmpLiming liming, SoilRegion region) {
        return new SmpLimingResponse(
                liming.smpIndex(),
                liming.targetPh().getLabel(),
                liming.tabulatedDoseTons(),
                liming.limestonePrnt(),
                liming.correctionFactor(),
                liming.referenceDosePerHectareTons(),
                LimeApplicationResponse.from(liming.application()),
                liming.dosePerHectareTons(),
                liming.totalTons(),
                region.methodWarning(liming.method()),
                liming.lowBufferWarning(),
                liming.noTillWarning(),
                CalculationStepResponse.from(liming.steps()),
                MethodReferenceResponse.from(liming.method()));
    }
}
