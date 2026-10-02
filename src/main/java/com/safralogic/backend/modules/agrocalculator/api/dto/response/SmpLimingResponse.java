package com.safralogic.backend.modules.agrocalculator.api.dto.response;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;
import com.safralogic.backend.modules.agrocalculator.domain.model.LowBufferLiming;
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
        @Schema(description = "Dose pelas equações de MO e Al (solo pouco tamponado); ausente sem SMP acima de 6,3 ou sem MO e Al") LowBufferResponse lowBuffer,
        @Schema(description = "Custo pela dose aplicada e o preço informado; ausente sem preço") CorrectionCostResponse cost,
        @Schema(description = "Fita de cálculo, na ordem da conta") List<CalculationStepResponse> steps,
        @Schema(description = "Método, fórmula, fonte e premissas") MethodReferenceResponse method) {

    @Schema(description = "Calagem de solo pouco tamponado pelas equações do manual RS/SC (item 5.2.1)")
    public record LowBufferResponse(
            @Schema(description = "MO usada, em %", example = "1.5") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal organicMatterPercent,
            @Schema(description = "Al usado, em cmolc/dm3", example = "0.4") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal aluminumCmolc,
            @Schema(description = "NC da equação (PRNT 100%, 0-20 cm), em t/ha; zero quando a conta dá negativa", example = "1.67") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal requirementTons,
            @Schema(description = "NC corrigida pelo PRNT, em t/ha", example = "1.67") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal referenceDosePerHectareTons,
            @Schema(description = "Quantidade a aplicar pela equação, em t/ha", example = "1.67") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal dosePerHectareTons,
            @Schema(description = "Total para a área pela equação, em toneladas") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal totalTons) {

        static LowBufferResponse from(LowBufferLiming lowBuffer) {
            return lowBuffer == null ? null
                    : new LowBufferResponse(lowBuffer.organicMatterPercent(), lowBuffer.aluminumCmolc(),
                            lowBuffer.requirementTons(), lowBuffer.referenceDosePerHectareTons(),
                            lowBuffer.dosePerHectareTons(), lowBuffer.totalTons());
        }
    }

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
                LowBufferResponse.from(liming.lowBuffer()),
                CorrectionCostResponse.from(liming.cost()),
                CalculationStepResponse.from(liming.steps()),
                MethodReferenceResponse.from(liming.method()));
    }
}
