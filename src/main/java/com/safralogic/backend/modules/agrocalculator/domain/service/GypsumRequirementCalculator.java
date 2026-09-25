package com.safralogic.backend.modules.agrocalculator.domain.service;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;
import com.safralogic.backend.modules.agrocalculator.domain.dto.GypsumRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ClayUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CropCycleType;
import com.safralogic.backend.modules.agrocalculator.domain.enums.GypsumRecommendation;
import com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicRounding;
import com.safralogic.backend.modules.agrocalculator.domain.model.GypsumRequirement;

/**
 * Dose de gesso agrícola em função do teor de argila e critério de indicação
 * pela camada subsuperficial. Fonte: SOUSA, LOBATO & REIN, Uso de gesso
 * agrícola nos solos do Cerrado, Circular Técnica 32, Embrapa Cerrados, 2005.
 *
 * A dose é sempre devolvida, mesmo sem indicação: o agrônomo costuma querer o
 * número de referência antes de decidir amostrar a subsuperfície.
 */
public class GypsumRequirementCalculator {

    private static final BigDecimal ALUMINUM_SATURATION_THRESHOLD = new BigDecimal("20");
    private static final BigDecimal CALCIUM_THRESHOLD_CMOLC = new BigDecimal("0.5");
    private static final int DOSE_SCALE = 0;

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

    public GypsumRequirement calculate(GypsumRequirementDomainRequest request) {
        BigDecimal clayPercent = clayPercent(request);
        CropCycleType cropCycleType = requireCropCycleType(request.cropCycleType());

        BigDecimal dosePerHectare = cropCycleType.getGypsumClayFactor()
                .multiply(clayPercent)
                .setScale(DOSE_SCALE, AgronomicRounding.MODE);

        return new GypsumRequirement(
                dosePerHectare,
                total(dosePerHectare, request.areaHectares()),
                recommendation(request),
                recommendationReason(request),
                AgronomicMethod.GYPSUM_CLAY_CONTENT);
    }

    private static GypsumRecommendation recommendation(GypsumRequirementDomainRequest request) {
        BigDecimal aluminumSaturation = request.subsurfaceAluminumSaturation();
        BigDecimal calcium = calciumInCmolc(request);

        if (aluminumSaturation == null && calcium == null) {
            return GypsumRecommendation.UNDETERMINED;
        }
        boolean aluminumAboveLimit = aluminumSaturation != null
                && aluminumSaturation.compareTo(ALUMINUM_SATURATION_THRESHOLD) > 0;
        boolean calciumBelowLimit = calcium != null
                && calcium.compareTo(CALCIUM_THRESHOLD_CMOLC) < 0;

        return aluminumAboveLimit || calciumBelowLimit
                ? GypsumRecommendation.RECOMMENDED
                : GypsumRecommendation.NOT_RECOMMENDED;
    }

    private static String recommendationReason(GypsumRequirementDomainRequest request) {
        BigDecimal aluminumSaturation = request.subsurfaceAluminumSaturation();
        BigDecimal calcium = calciumInCmolc(request);

        if (aluminumSaturation == null && calcium == null) {
            return REASON_UNDETERMINED;
        }
        if (aluminumSaturation != null
                && aluminumSaturation.compareTo(ALUMINUM_SATURATION_THRESHOLD) > 0) {
            return REASON_ALUMINUM.formatted(inBrazilianFormat(aluminumSaturation));
        }
        if (calcium != null && calcium.compareTo(CALCIUM_THRESHOLD_CMOLC) < 0) {
            return REASON_CALCIUM.formatted(inBrazilianFormat(calcium));
        }
        return REASON_HEALTHY_SUBSOIL;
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
