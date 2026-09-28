package com.safralogic.backend.modules.agrocalculator.domain.service;

import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.operand;
import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.result;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;
import com.safralogic.backend.modules.agrocalculator.domain.dto.LimingRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicRounding;
import com.safralogic.backend.modules.agrocalculator.domain.model.CalculationStep;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimeApplication;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimingRequirement;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimingSteps;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;

/**
 * Necessidade de calagem pelo método da saturação por bases:
 * NC (t/ha) = T x (V2 - V1) / 100 x f, com f = 100 / PRNT.
 * Fonte: SOUSA & LOBATO, Circular Técnica 33, EMBRAPA-CPAC, 1996.
 *
 * A NC vale para 0-20 cm em área total; a quantidade a aplicar se ajusta pela
 * profundidade de incorporação e pela superfície coberta (LimeApplication,
 * 5ª Aproximação, CFSEMG 1999).
 *
 * O fator de correção entra na conta em precisão plena e só é arredondado para
 * exibição: arredondar antes de multiplicar deslocaria a dose (com PRNT 85 a
 * diferença já aparece na segunda casa).
 */
public class LimingRequirementCalculator {

    private static final MathContext PRECISION = MathContext.DECIMAL64;
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final int DOSE_SCALE = 2;
    private static final int PERCENTAGE_SCALE = 1;
    private static final int FACTOR_SCALE = 4;
    private static final String METHOD_REFERENCE = "Circular Técnica 33 (Embrapa Cerrados)";

    public LimingRequirement calculate(LimingRequirementDomainRequest request) {
        SoilSample sample = requireSample(request);
        BigDecimal target = requireTargetBaseSaturation(request.targetBaseSaturation());
        BigDecimal correctionFactor = ONE_HUNDRED.divide(requirePrnt(request.limestonePrnt()), PRECISION);

        BigDecimal currentBaseSaturation = sample.baseSaturation();
        BigDecimal totalCec = sample.totalCec();
        LimeApplication application = request.application() == null
                ? LimeApplication.standard()
                : request.application();
        BigDecimal referenceDose = referenceDose(totalCec, currentBaseSaturation, target, correctionFactor);
        // Um arredondamento só, no fim: a dose ajustada parte da NC em precisão plena.
        BigDecimal dosePerHectare = application.apply(referenceDose)
                .setScale(DOSE_SCALE, AgronomicRounding.MODE);

        BigDecimal totalTons = total(dosePerHectare, request.areaHectares());

        return new LimingRequirement(
                currentBaseSaturation.setScale(PERCENTAGE_SCALE, AgronomicRounding.MODE),
                target.setScale(PERCENTAGE_SCALE, AgronomicRounding.MODE),
                totalCec.setScale(DOSE_SCALE, AgronomicRounding.MODE),
                correctionFactor.setScale(DOSE_SCALE, AgronomicRounding.MODE),
                referenceDose.setScale(DOSE_SCALE, AgronomicRounding.MODE),
                application,
                dosePerHectare,
                totalTons,
                steps(sample, target, request.limestonePrnt(), correctionFactor, referenceDose,
                        application, dosePerHectare, request.areaHectares(), totalTons),
                AgronomicMethod.LIMING_BASE_SATURATION);
    }

    /**
     * Fita de cálculo, na ordem da conta. Operandos em precisão plena (até 4 casas
     * na formatação) para a conta à mão fechar; resultados na escala do visor. O
     * passo do ajuste só aparece quando a aplicação não é a de referência.
     */
    private static List<CalculationStep> steps(SoilSample sample, BigDecimal target, BigDecimal prnt,
            BigDecimal correctionFactor, BigDecimal referenceDose, LimeApplication application,
            BigDecimal dosePerHectare, BigDecimal areaHectares, BigDecimal totalTons) {
        BigDecimal sumOfBases = sample.sumOfBases();
        BigDecimal totalCec = sample.totalCec();
        BigDecimal current = sample.baseSaturation();
        List<CalculationStep> steps = new ArrayList<>();

        steps.add(new CalculationStep("CTC a pH 7,0 (T)", "T = SB + (H+Al)",
                operand(sumOfBases) + " + " + operand(sample.potentialAcidityInCmolc()) + " = "
                        + result(totalCec, DOSE_SCALE),
                AgronomicRounding.round(totalCec, DOSE_SCALE), "cmolc/dm³", SoilSample.SOURCE_REFERENCE));
        steps.add(new CalculationStep("Saturação por bases atual (V1)", "V1 = 100 × SB / T",
                "100 × " + operand(sumOfBases) + " / " + operand(totalCec) + " = "
                        + result(current, PERCENTAGE_SCALE),
                AgronomicRounding.round(current, PERCENTAGE_SCALE), "%", SoilSample.SOURCE_REFERENCE));
        steps.add(new CalculationStep("Fator do PRNT (f)", "f = 100 / PRNT",
                "100 / " + operand(prnt) + " = " + operand(correctionFactor),
                AgronomicRounding.round(correctionFactor, FACTOR_SCALE), null, METHOD_REFERENCE));
        steps.add(new CalculationStep("Necessidade de calagem (NC)", "NC = T × (V2 − V1) / 100 × f",
                referenceDose.signum() == 0
                        ? "V1 (" + operand(current) + ") já alcança V2 (" + operand(target) + "): sem calagem"
                        : operand(totalCec) + " × (" + operand(target) + " − " + operand(current)
                                + ") / 100 × " + operand(correctionFactor) + " = "
                                + result(referenceDose, DOSE_SCALE),
                AgronomicRounding.round(referenceDose, DOSE_SCALE), "t/ha", METHOD_REFERENCE));
        steps.addAll(LimingSteps.adjustment(referenceDose, application, dosePerHectare));
        steps.addAll(LimingSteps.areaTotal(dosePerHectare, areaHectares, totalTons));
        return List.copyOf(steps);
    }

    /**
     * NC em precisão plena. Saturação atual já no alvo não vira dose negativa:
     * não há calagem a fazer.
     */
    private static BigDecimal referenceDose(BigDecimal totalCec, BigDecimal current, BigDecimal target,
            BigDecimal correctionFactor) {
        BigDecimal gap = target.subtract(current);
        if (gap.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        return totalCec.multiply(gap)
                .divide(ONE_HUNDRED, PRECISION)
                .multiply(correctionFactor, PRECISION);
    }

    /** O total parte da dose já arredondada, que é a que vai ser comprada e aplicada. */
    private static BigDecimal total(BigDecimal dosePerHectare, BigDecimal areaHectares) {
        return areaHectares == null
                ? null
                : dosePerHectare.multiply(areaHectares).setScale(DOSE_SCALE, AgronomicRounding.MODE);
    }

    private static SoilSample requireSample(LimingRequirementDomainRequest request) {
        if (request.sample() == null) {
            throw missing("sample");
        }
        return request.sample();
    }

    private static BigDecimal requireTargetBaseSaturation(BigDecimal target) {
        if (target == null) {
            throw missing("targetBaseSaturation");
        }
        if (target.signum() < 0 || target.compareTo(ONE_HUNDRED) > 0) {
            throw new AgroCalculationBusinessException(
                    AgroCalculationErrorCode.AGRO_CALCULATION_NEGATIVE_VALUE,
                    "Saturação por bases desejada fora da faixa de 0 a 100: " + target);
        }
        return target;
    }

    private static BigDecimal requirePrnt(BigDecimal prnt) {
        if (prnt == null) {
            throw missing("limestonePrnt");
        }
        if (prnt.signum() <= 0) {
            throw new AgroCalculationBusinessException(
                    AgroCalculationErrorCode.AGRO_CALCULATION_NEGATIVE_VALUE,
                    "PRNT do calcário deve ser maior que zero: " + prnt);
        }
        return prnt;
    }

    private static AgroCalculationBusinessException missing(String field) {
        return new AgroCalculationBusinessException(
                AgroCalculationErrorCode.AGRO_CALCULATION_MISSING_VALUE,
                "Dado obrigatório ausente: " + field);
    }
}
