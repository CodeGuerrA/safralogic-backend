package com.safralogic.backend.modules.agrocalculator.domain.service;

import java.math.BigDecimal;
import java.math.MathContext;

import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;
import com.safralogic.backend.modules.agrocalculator.domain.dto.LimingRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicRounding;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimeApplication;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimingRequirement;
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

        return new LimingRequirement(
                currentBaseSaturation.setScale(PERCENTAGE_SCALE, AgronomicRounding.MODE),
                target.setScale(PERCENTAGE_SCALE, AgronomicRounding.MODE),
                totalCec.setScale(DOSE_SCALE, AgronomicRounding.MODE),
                correctionFactor.setScale(DOSE_SCALE, AgronomicRounding.MODE),
                referenceDose.setScale(DOSE_SCALE, AgronomicRounding.MODE),
                application,
                dosePerHectare,
                total(dosePerHectare, request.areaHectares()),
                AgronomicMethod.LIMING_BASE_SATURATION);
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
