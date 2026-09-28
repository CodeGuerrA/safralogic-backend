package com.safralogic.backend.modules.agrocalculator.domain.model;

import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.operand;
import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.result;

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

    /** Ajuste QC = NC × SC/100 × PF/20; vazio quando a aplicação é a de referência. */
    public static List<CalculationStep> adjustment(BigDecimal referenceDose, LimeApplication application,
            BigDecimal dosePerHectare) {
        if (application.matchesReference()) {
            return List.of();
        }
        return List.of(new CalculationStep("Quantidade a aplicar (QC)", "QC = NC × SC/100 × PF/20",
                operand(referenceDose) + " × " + operand(application.coveredSurfacePercent()) + "/100 × "
                        + operand(application.incorporationDepthCm()) + "/20 = "
                        + result(dosePerHectare, DOSE_SCALE),
                dosePerHectare, "t/ha", LimeApplication.SOURCE_REFERENCE));
    }

    /** O total parte da dose aplicada já arredondada, que é a que se compra; vazio sem área. */
    public static List<CalculationStep> areaTotal(BigDecimal dosePerHectare, BigDecimal areaHectares,
            BigDecimal totalTons) {
        if (totalTons == null) {
            return List.of();
        }
        return List.of(new CalculationStep("Total para a área", "Total = dose aplicada × área",
                result(dosePerHectare, DOSE_SCALE) + " × " + operand(areaHectares) + " = "
                        + result(totalTons, DOSE_SCALE),
                totalTons, "t", null));
    }
}
