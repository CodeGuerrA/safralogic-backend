package com.safralogic.backend.modules.agrocalculator.domain.service;

import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.operand;
import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.result;
import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.rounded;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.dto.GypsumRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ClayUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CropCycleType;
import com.safralogic.backend.modules.agrocalculator.domain.exception.AgroCalculationInputException;
import com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicRounding;
import com.safralogic.backend.modules.agrocalculator.domain.model.CalculationStep;
import com.safralogic.backend.modules.agrocalculator.domain.model.CorrectionCosts;
import com.safralogic.backend.modules.agrocalculator.domain.model.GypsumRequirement;
import com.safralogic.backend.modules.agrocalculator.domain.model.SubsoilGypsumCriterion.Indication;
import com.safralogic.backend.modules.agrocalculator.domain.model.SubsoilGypsumCriterion;

/**
 * Dose de gesso agrícola em função do teor de argila e critério de indicação
 * pela camada subsuperficial. Fonte: SOUSA, LOBATO & REIN, Uso de gesso
 * agrícola nos solos do Cerrado, Circular Técnica 32, Embrapa Cerrados, 2005:
 * "se a saturação de alumínio for maior que 20% ou o teor de cálcio for menor
 * que 0,5 cmolc/dm³" e "D.G. (kg/ha) = 50 x Argila (%)" (anuais) ou 75 (perenes).
 *
 * A dose é sempre devolvida, mesmo sem indicação: o agrônomo costuma querer o
 * número de referência antes de decidir amostrar a subsuperfície.
 */
public class GypsumRequirementCalculator {

    /** "se a saturação de alumínio for maior que 20% ou o teor de cálcio for menor que 0,5 cmolc/dm³". */
    private static final SubsoilGypsumCriterion CRITERION = new SubsoilGypsumCriterion(
            new BigDecimal("20"), new BigDecimal("0.5"), CationUnit.CMOLC_DM3,
            "Sem dados da camada subsuperficial. Amostre 20-40 cm e 40-60 cm (mais 60-80 cm em "
                    + "culturas perenes) e informe saturação por alumínio ou cálcio.",
            "na camada subsuperficial informada (a CT 32 considera 20-40 e 40-60 cm)");
    private static final int DOSE_SCALE = 0;
    private static final int CLAY_SCALE = 1;
    private static final String SOURCE = "Circular Técnica 32 (Embrapa Cerrados)";

    public GypsumRequirement calculate(GypsumRequirementDomainRequest request) {
        BigDecimal clayPercent = clayPercent(request);
        CropCycleType cropCycleType = requireCropCycleType(request.cropCycleType());

        BigDecimal exactDose = cropCycleType.getGypsumClayFactor().multiply(clayPercent);
        BigDecimal dosePerHectare = exactDose.setScale(DOSE_SCALE, AgronomicRounding.MODE);
        BigDecimal totalKg = total(dosePerHectare, request.areaHectares());
        Indication indication = CRITERION.evaluate(request.subsurfaceAluminumSaturation(),
                request.subsurfaceCalcium(), request.calciumUnit());

        CorrectionCosts.Priced priced = CorrectionCosts.gypsum(request.price(), dosePerHectare, totalKg);
        List<CalculationStep> steps = new ArrayList<>(
                steps(request, clayPercent, cropCycleType, indication, exactDose, dosePerHectare));
        steps.addAll(priced.steps());

        return new GypsumRequirement(
                dosePerHectare,
                totalKg,
                indication.recommendation(),
                indication.reason(),
                priced.cost(),
                List.copyOf(steps),
                AgronomicMethod.GYPSUM_CLAY_CONTENT);
    }

    /** Fita na ordem da CT 32: argila em % (se veio em g/kg), indicação, dose e total. */
    private static List<CalculationStep> steps(GypsumRequirementDomainRequest request, BigDecimal clayPercent,
            CropCycleType cropCycleType, Indication indication, BigDecimal exactDose, BigDecimal dosePerHectare) {
        List<CalculationStep> steps = new ArrayList<>();
        if (request.clayUnit() == ClayUnit.G_KG) {
            steps.add(new CalculationStep("Argila em %", "argila (%) = argila (g/kg) ÷ 10",
                    operand(request.clayContent()) + " ÷ 10 = " + result(clayPercent, CLAY_SCALE),
                    AgronomicRounding.round(clayPercent, CLAY_SCALE), "%", null));
        }
        steps.add(new CalculationStep("Indicação do gesso", CRITERION.formula(), indication.stepText(), null, null,
                SOURCE));
        BigDecimal factor = cropCycleType.getGypsumClayFactor();
        steps.add(new CalculationStep("Dose de gesso (DG)", "DG = " + operand(factor) + " × argila (%)",
                operand(factor) + " × " + operand(clayPercent) + " = " + rounded(exactDose, DOSE_SCALE),
                dosePerHectare, "kg/ha", SOURCE));
        if (request.areaHectares() != null) {
            BigDecimal exactTotal = dosePerHectare.multiply(request.areaHectares());
            steps.add(new CalculationStep("Total para a área", "Total = DG × área",
                    result(dosePerHectare, DOSE_SCALE) + " × " + operand(request.areaHectares()) + " = "
                            + rounded(exactTotal, DOSE_SCALE),
                    AgronomicRounding.round(exactTotal, DOSE_SCALE), "kg", null));
        }
        return List.copyOf(steps);
    }

    private static BigDecimal clayPercent(GypsumRequirementDomainRequest request) {
        if (request.clayContent() == null) {
            throw missing("clayContent");
        }
        if (request.clayContent().signum() < 0) {
            throw new AgroCalculationInputException(
                    AgroCalculationErrorCode.AGRO_CALCULATION_NEGATIVE_VALUE,
                    "Teor de argila negativo não é válido: " + request.clayContent());
        }
        ClayUnit unit = request.clayUnit() == null ? ClayUnit.PERCENT : request.clayUnit();
        return unit.toPercent(request.clayContent());
    }

    private static CropCycleType requireCropCycleType(CropCycleType cropCycleType) {
        if (cropCycleType == null) {
            throw missing("cropCycleType");
        }
        return cropCycleType;
    }

    private static BigDecimal total(BigDecimal dosePerHectare, BigDecimal areaHectares) {
        return areaHectares == null
                ? null
                : dosePerHectare.multiply(areaHectares).setScale(DOSE_SCALE, AgronomicRounding.MODE);
    }

    private static AgroCalculationInputException missing(String field) {
        return new AgroCalculationInputException(
                AgroCalculationErrorCode.AGRO_CALCULATION_MISSING_VALUE,
                "Dado obrigatório ausente: " + field);
    }
}
