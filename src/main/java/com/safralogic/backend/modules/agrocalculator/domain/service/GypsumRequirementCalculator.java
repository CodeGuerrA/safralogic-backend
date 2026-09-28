package com.safralogic.backend.modules.agrocalculator.domain.service;

import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.operand;
import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.result;
import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.rounded;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;
import com.safralogic.backend.modules.agrocalculator.domain.dto.GypsumRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ClayUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CropCycleType;
import com.safralogic.backend.modules.agrocalculator.domain.enums.GypsumRecommendation;
import com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicRounding;
import com.safralogic.backend.modules.agrocalculator.domain.model.CalculationStep;
import com.safralogic.backend.modules.agrocalculator.domain.model.GypsumRequirement;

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

    private static final BigDecimal ALUMINUM_SATURATION_THRESHOLD = new BigDecimal("20");
    private static final BigDecimal CALCIUM_THRESHOLD_CMOLC = new BigDecimal("0.5");
    private static final int DOSE_SCALE = 0;
    private static final int CLAY_SCALE = 1;
    private static final String SOURCE = "Circular Técnica 32 (Embrapa Cerrados)";

    private static final String REASON_ALUMINUM =
            "Saturação por alumínio de %s%% na subsuperfície, acima do limite de 20%%.";
    private static final String REASON_CALCIUM =
            "Cálcio de %s cmolc/dm3 na subsuperfície, abaixo do limite de 0,5 cmolc/dm3.";
    /** Sem placeholder: esta constante é devolvida direto, sem passar por formatted(). */
    private static final String REASON_HEALTHY_SUBSOIL =
            "Subsuperfície sem impedimento químico: alumínio até 20% e cálcio a partir de "
                    + "0,5 cmolc/dm3.";
    private static final String REASON_UNDETERMINED =
            "Sem dados da camada subsuperficial. Amostre 20-40 cm e 40-60 cm (mais 60-80 cm em "
                    + "culturas perenes) e informe saturação por alumínio ou cálcio.";

    /** Uma decisão só, de onde saem o status, a justificativa e o passo da fita. */
    private record Indication(GypsumRecommendation recommendation, String reason, String stepText) {
    }

    public GypsumRequirement calculate(GypsumRequirementDomainRequest request) {
        BigDecimal clayPercent = clayPercent(request);
        CropCycleType cropCycleType = requireCropCycleType(request.cropCycleType());

        BigDecimal exactDose = cropCycleType.getGypsumClayFactor().multiply(clayPercent);
        BigDecimal dosePerHectare = exactDose.setScale(DOSE_SCALE, AgronomicRounding.MODE);
        BigDecimal totalKg = total(dosePerHectare, request.areaHectares());
        Indication indication = indication(request);

        return new GypsumRequirement(
                dosePerHectare,
                totalKg,
                indication.recommendation(),
                indication.reason(),
                steps(request, clayPercent, cropCycleType, indication, exactDose, dosePerHectare),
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
        steps.add(new CalculationStep("Indicação do gesso",
                "m% > 20 ou Ca < 0,5 cmolc/dm³ na camada de 20-40 cm", indication.stepText(), null, null,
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

    private static Indication indication(GypsumRequirementDomainRequest request) {
        BigDecimal aluminumSaturation = request.subsurfaceAluminumSaturation();
        BigDecimal calcium = calciumInCmolc(request);

        if (aluminumSaturation == null && calcium == null) {
            return new Indication(GypsumRecommendation.UNDETERMINED, REASON_UNDETERMINED,
                    "sem m% nem Ca da camada de 20-40 cm: indicação indeterminada");
        }
        if (aluminumSaturation != null && aluminumSaturation.compareTo(ALUMINUM_SATURATION_THRESHOLD) > 0) {
            return new Indication(GypsumRecommendation.RECOMMENDED,
                    REASON_ALUMINUM.formatted(inBrazilianFormat(aluminumSaturation)),
                    "m% " + operand(aluminumSaturation) + " > 20: indicado");
        }
        if (calcium != null && calcium.compareTo(CALCIUM_THRESHOLD_CMOLC) < 0) {
            return new Indication(GypsumRecommendation.RECOMMENDED,
                    REASON_CALCIUM.formatted(inBrazilianFormat(calcium)),
                    "Ca " + operand(calcium) + " < 0,5 cmolc/dm³: indicado");
        }
        StringJoiner healthy = new StringJoiner(" e ");
        if (aluminumSaturation != null) {
            healthy.add("m% " + operand(aluminumSaturation) + " ≤ 20");
        }
        if (calcium != null) {
            healthy.add("Ca " + operand(calcium) + " ≥ 0,5 cmolc/dm³");
        }
        return new Indication(GypsumRecommendation.NOT_RECOMMENDED, REASON_HEALTHY_SUBSOIL,
                healthy + ": não indicado");
    }

    /** A justificativa é lida pelo agrônomo: decimal com vírgula, como no laudo. */
    private static String inBrazilianFormat(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    private static BigDecimal calciumInCmolc(GypsumRequirementDomainRequest request) {
        CationUnit unit = request.calciumUnit() == null ? CationUnit.CMOLC_DM3 : request.calciumUnit();
        return unit.toCmolcPerDm3(request.subsurfaceCalcium());
    }

    private static BigDecimal clayPercent(GypsumRequirementDomainRequest request) {
        if (request.clayContent() == null) {
            throw missing("clayContent");
        }
        if (request.clayContent().signum() < 0) {
            throw new AgroCalculationBusinessException(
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

    private static AgroCalculationBusinessException missing(String field) {
        return new AgroCalculationBusinessException(
                AgroCalculationErrorCode.AGRO_CALCULATION_MISSING_VALUE,
                "Dado obrigatório ausente: " + field);
    }
}
