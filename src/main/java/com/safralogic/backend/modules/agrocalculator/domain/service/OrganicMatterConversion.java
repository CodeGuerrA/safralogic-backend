package com.safralogic.backend.modules.agrocalculator.domain.service;

import java.math.BigDecimal;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationUnit;

/**
 * A MO de uma unidade para outra. % e g/dm³ são de volume (Boletim 100, item 3.2: 1 % = 10
 * g/dm³), dag/kg e g/kg de massa (1 dag/kg = 10 g/kg): dentro da mesma base a conversão é exata;
 * entre bases supõe densidade 1 e a premissa sai escrita (decisão do Carlos, 30/09). Usada pela
 * interpretação (INT-01) e pelo N do milho (INT-03).
 */
public final class OrganicMatterConversion {

    private OrganicMatterConversion() {
    }

    public static BigDecimal convert(BigDecimal value, InterpretationUnit from, InterpretationUnit to,
            List<String> assumptions) {
        if (from == to) {
            return value;
        }
        BigDecimal converted = value.multiply(perHundred(to)).divide(perHundred(from));
        if (isVolumeBasis(from) != isVolumeBasis(to)) {
            assumptions.add("MO do laudo em " + from.getSymbol() + " (base de " + (isVolumeBasis(from) ? "volume" : "massa")
                    + ") comparada com a tabela em " + to.getSymbol() + " supondo densidade do solo 1: "
                    + decimal(value) + " " + from.getSymbol() + " = " + decimal(converted) + " " + to.getSymbol() + ".");
        }
        return converted;
    }

    /** % e dag/kg são partes por cem; g/dm³ e g/kg, por mil. */
    private static BigDecimal perHundred(InterpretationUnit unit) {
        return unit == InterpretationUnit.PERCENT || unit == InterpretationUnit.DAG_KG ? BigDecimal.ONE : BigDecimal.TEN;
    }

    private static boolean isVolumeBasis(InterpretationUnit unit) {
        return unit == InterpretationUnit.PERCENT || unit == InterpretationUnit.G_DM3;
    }

    private static String decimal(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString().replace('.', ',');
    }
}
