package com.safralogic.backend.modules.agrocalculator.domain.model;

import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.operand;
import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.result;
import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.rounded;

import java.math.BigDecimal;
import java.util.List;

/**
 * Passos da fita que as duas calagens (V% e SMP) têm em comum: o ajuste da NC
 * pela aplicação e o total da área. Fonte única para os dois métodos não
 * escreverem a mesma conta de jeitos diferentes.
 */
public final class LimingSteps {

    private static final int DOSE_SCALE = 2;

    private LimingSteps() {
    }

    /**
     * Ajuste QC = NC × SC/100 × PF/20, com o valor exato antes do arredondamento;
     * vazio quando a aplicação é a de referência.
     */
    public static List<CalculationStep> adjustment(BigDecimal referenceDose, LimeApplication application,
            BigDecimal exactDose) {
        if (application.matchesReference()) {
            return List.of();
        }
        return List.of(new CalculationStep("Quantidade a aplicar (QC)", "QC = NC × SC/100 × PF/20",
                operand(referenceDose) + " × " + operand(application.coveredSurfacePercent()) + "/100 × "
                        + operand(application.incorporationDepthCm()) + "/20 = "
                        + rounded(exactDose, DOSE_SCALE),
                AgronomicRounding.round(exactDose, DOSE_SCALE), "t/ha", LimeApplication.SOURCE_REFERENCE));
    }

    /**
     * O total parte da dose aplicada já arredondada, que é a que se compra, pela
     * mesma conta que as calculadoras usam para totalTons; vazio sem área.
     */
    public static List<CalculationStep> areaTotal(BigDecimal dosePerHectare, BigDecimal areaHectares) {
        if (areaHectares == null) {
            return List.of();
        }
        BigDecimal exactTotal = dosePerHectare.multiply(areaHectares);
        return List.of(new CalculationStep("Total para a área", "Total = dose aplicada × área",
                result(dosePerHectare, DOSE_SCALE) + " × " + operand(areaHectares) + " = "
                        + rounded(exactTotal, DOSE_SCALE),
                AgronomicRounding.round(exactTotal, DOSE_SCALE), "t", null));
    }
}
