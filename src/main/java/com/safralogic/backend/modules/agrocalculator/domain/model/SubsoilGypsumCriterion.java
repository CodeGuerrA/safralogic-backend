package com.safralogic.backend.modules.agrocalculator.domain.model;

import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.operand;

import java.math.BigDecimal;
import java.util.StringJoiner;

import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.GypsumRecommendation;

/**
 * Critério de indicação do gesso pela subsuperfície. O formato da decisão é
 * um só em todos os manuais: saturação por alumínio acima do limite OU cálcio
 * abaixo do limite indica o gesso; sem nenhum dos dois dados, a indicação fica
 * indeterminada, nunca negativa. Os limites e a unidade do cálcio são de cada
 * manual (CT 32: m% > 20 ou Ca < 0,5 cmolc/dm3; Boletim 100: m% > 40 ou 50 e
 * Ca < 4 mmolc/dm3) e ficam com a calculadora do método.
 *
 * @param maxAluminumSaturation saturação por Al acima da qual o gesso é indicado, %
 * @param minCalcium cálcio abaixo do qual o gesso é indicado, na unidade do manual
 * @param calciumUnit unidade em que o manual escreve o limite do cálcio
 * @param undeterminedReason o que fazer quando faltam os dados da subsuperfície
 * @param layerText a camada que o manual avalia, como a fita a escreve ("camada de 20-40 cm" no Boletim 100)
 */
public record SubsoilGypsumCriterion(
        BigDecimal maxAluminumSaturation,
        BigDecimal minCalcium,
        CationUnit calciumUnit,
        String undeterminedReason,
        String layerText) {

    /** Uma decisão só, de onde saem o status, a justificativa e o passo da fita. */
    public record Indication(GypsumRecommendation recommendation, String reason, String stepText) {
    }

    /** A fórmula do passo "Indicação do gesso" da fita. */
    public String formula() {
        return "m% > " + operand(maxAluminumSaturation) + " ou Ca < " + calciumLimit()
                + " " + layerText;
    }

    /**
     * @param aluminumSaturation saturação por Al da subsuperfície, %; opcional
     * @param calcium cálcio da subsuperfície na unidade informada; opcional
     * @param informedUnit unidade do cálcio informado; nula vale cmolc/dm3
     */
    public Indication evaluate(BigDecimal aluminumSaturation, BigDecimal calcium, CationUnit informedUnit) {
        CationUnit unit = informedUnit == null ? CationUnit.CMOLC_DM3 : informedUnit;
        BigDecimal calciumInManualUnit = calciumUnit.fromCmolcPerDm3(unit.toCmolcPerDm3(calcium));

        if (aluminumSaturation == null && calciumInManualUnit == null) {
            return new Indication(GypsumRecommendation.UNDETERMINED, undeterminedReason,
                    "sem m% nem Ca da subsuperfície: indicação indeterminada");
        }
        if (aluminumSaturation != null && aluminumSaturation.compareTo(maxAluminumSaturation) > 0) {
            return new Indication(GypsumRecommendation.RECOMMENDED,
                    "Saturação por alumínio de " + operand(aluminumSaturation)
                            + "% na subsuperfície, acima do limite de " + operand(maxAluminumSaturation) + "%.",
                    "m% " + operand(aluminumSaturation) + " > " + operand(maxAluminumSaturation) + ": indicado");
        }
        if (calciumInManualUnit != null && calciumInManualUnit.compareTo(minCalcium) < 0) {
            return new Indication(GypsumRecommendation.RECOMMENDED,
                    "Cálcio de " + operand(calciumInManualUnit) + " " + calciumUnit.getSymbol()
                            + " na subsuperfície, abaixo do limite de " + calciumLimit() + ".",
                    "Ca " + operand(calciumInManualUnit) + " < " + calciumLimit() + ": indicado");
        }
        StringJoiner healthy = new StringJoiner(" e ");
        if (aluminumSaturation != null) {
            healthy.add("m% " + operand(aluminumSaturation) + " ≤ " + operand(maxAluminumSaturation));
        }
        if (calciumInManualUnit != null) {
            healthy.add("Ca " + operand(calciumInManualUnit) + " ≥ " + calciumLimit());
        }
        return new Indication(GypsumRecommendation.NOT_RECOMMENDED,
                "Subsuperfície sem impedimento químico: alumínio até " + operand(maxAluminumSaturation)
                        + "% e cálcio a partir de " + calciumLimit() + ".",
                healthy + ": não indicado");
    }

    private String calciumLimit() {
        return operand(minCalcium) + " " + calciumUnit.getSymbol();
    }
}
