package com.safralogic.backend.modules.soilanalysis.domain.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.safralogic.backend.modules.soilanalysis.domain.enums.ClayReportedUnit;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExchangeableCation;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ReportedUnit;

/**
 * Traz o teor da unidade que o laudo imprime para a unidade canônica do
 * sistema (cmolc/dm3 para cátions e H+Al, % para argila).
 *
 * Mora na fronteira da extração de propósito: SoilSample, CationUnit e
 * ClayUnit continuam intocados, e os três cálculos já testados não mudam.
 */
public class CationConcentrationConverter {

    private static final int SCALE = 4;
    private static final RoundingMode MODE = RoundingMode.HALF_EVEN;
    private static final BigDecimal MMOLC_TO_CMOLC = new BigDecimal("0.1");
    private static final BigDecimal CMOLC_TO_MMOLC = BigDecimal.TEN;
    private static final BigDecimal G_KG_TO_PERCENT = new BigDecimal("0.1");

    /**
     * Acidez potencial (H+Al) não é um cátion com peso equivalente: é resultado
     * de titulação, sempre reportado em cmolc/dm3 ou mmolc/dm3. Um laudo que a
     * trouxesse em mg/dm3 não teria como ser convertido, então devolve null e
     * quem chama trata como teor ausente — em vez de aplicar o equivalente de
     * outro elemento e produzir um número errado com cara de certo.
     */
    public BigDecimal potentialAcidityToCmolcPerDm3(BigDecimal value, ReportedUnit unit) {
        if (value == null || unit == ReportedUnit.MG_DM3) {
            return null;
        }
        if (value.signum() < 0) {
            throw new IllegalArgumentException("Acidez potencial não pode ser negativa: " + value);
        }
        return unit == ReportedUnit.MMOLC_DM3 ? value.multiply(MMOLC_TO_CMOLC) : value;
    }

    /** Argila: 10 g/kg = 1 %. */
    public BigDecimal clayToPercent(BigDecimal value, ClayReportedUnit unit) {
        if (value == null) {
            return null;
        }
        return unit == ClayReportedUnit.G_KG ? value.multiply(G_KG_TO_PERCENT) : value;
    }

    public BigDecimal toCmolcPerDm3(BigDecimal value, ExchangeableCation cation, ReportedUnit unit) {
        if (value == null) {
            return null;
        }
        if (value.signum() < 0) {
            throw new IllegalArgumentException("Teor não pode ser negativo: " + value);
        }
        return switch (unit) {
            case CMOLC_DM3 -> value;
            case MMOLC_DM3 -> value.multiply(MMOLC_TO_CMOLC);
            case MG_DM3 -> value.divide(cation.getMilligramsPerCmolc(), SCALE, MODE);
        };
    }

    /**
     * Caminho inverso, só entre as unidades de carga: 1 cmolc/dm3 = 10 mmolc/dm3.
     * Para mg/dm3 o fator depende do peso equivalente de cada cátion, então não há
     * conversão sem saber qual é — recusa em vez de adivinhar.
     */
    public BigDecimal fromCmolcPerDm3(BigDecimal value, ReportedUnit unit) {
        return switch (unit) {
            case CMOLC_DM3 -> value;
            case MMOLC_DM3 -> value.multiply(CMOLC_TO_MMOLC);
            case MG_DM3 -> throw new IllegalArgumentException(
                    "Conversão para mg/dm3 depende do cátion; use cmolc/dm3 ou mmolc/dm3");
        };
    }
}
