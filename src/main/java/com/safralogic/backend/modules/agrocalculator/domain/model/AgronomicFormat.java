package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Formatação única dos números da fita de cálculo, em pt-BR.
 *
 * Operandos saem com até 4 casas (sem zeros à direita): mostrar o fator do PRNT
 * já arredondado em 2 casas (1,18) faria a conta à mão dar 3,54 onde o sistema
 * deu 3,53. Resultados saem na escala exibida no visor, arredondados pela NBR
 * 5891 (AgronomicRounding), para a fita e o visor mostrarem o mesmo número.
 * DecimalFormat não é thread-safe; cria-se um por chamada.
 */
public final class AgronomicFormat {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final int OPERAND_MAX_SCALE = 4;
    private static final int PRECISE_MAX_SCALE = 10;
    private static final BigDecimal HALF = new BigDecimal("0.5");

    private AgronomicFormat() {
    }

    public static String operand(BigDecimal value) {
        BigDecimal rounded = AgronomicRounding.round(value, OPERAND_MAX_SCALE).stripTrailingZeros();
        return format(rounded, Math.max(rounded.scale(), 0));
    }

    public static String result(BigDecimal value, int scale) {
        return format(AgronomicRounding.round(value, scale), scale);
    }

    /**
     * Resultado de um passo da fita. Sem arredondamento, só o número; com
     * arredondamento, o valor exato e a seta para o arredondado ("3,5294 → 3,53";
     * no empate exato, "0,375 → 0,38", que a NBR 5891 leva para o par).
     *
     * Assim quem refaz a conta à mão com operandos cortados (o V1 de 45,1613…)
     * e chega a 0,37499 vê que o exato é 0,375 e entende o arredondamento. O exato
     * nunca parece empate sem ser: 0,3749996 não aparece como "0,375 → 0,37", que
     * contradiria a norma; ganha casas até deixar de parecer empate.
     */
    public static String rounded(BigDecimal exact, int scale) {
        BigDecimal roundedValue = AgronomicRounding.round(exact, scale);
        String roundedText = format(roundedValue, scale);
        if (exact.compareTo(roundedValue) == 0) {
            return roundedText;
        }
        return precise(exact, scale) + " → " + roundedText;
    }

    private static String precise(BigDecimal exact, int scale) {
        boolean trueTie = isTie(exact, scale);
        for (int digits = OPERAND_MAX_SCALE; digits <= PRECISE_MAX_SCALE; digits++) {
            BigDecimal shown = AgronomicRounding.round(exact, digits).stripTrailingZeros();
            if (trueTie || !isTie(shown, scale)) {
                return format(shown, Math.max(shown.scale(), scale + 1));
            }
        }
        return format(AgronomicRounding.round(exact, PRECISE_MAX_SCALE), PRECISE_MAX_SCALE);
    }

    /** O valor deslocado para a casa do arredondamento termina exatamente em ,5? */
    private static boolean isTie(BigDecimal value, int scale) {
        BigDecimal shifted = value.movePointRight(scale).abs();
        return shifted.subtract(new BigDecimal(shifted.toBigInteger())).compareTo(HALF) == 0;
    }

    private static String format(BigDecimal value, int scale) {
        DecimalFormat format = new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(PT_BR));
        format.setMinimumFractionDigits(scale);
        format.setMaximumFractionDigits(scale);
        format.setRoundingMode(AgronomicRounding.MODE);
        return format.format(value);
    }
}
