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

    private AgronomicFormat() {
    }

    public static String operand(BigDecimal value) {
        BigDecimal rounded = AgronomicRounding.round(value, OPERAND_MAX_SCALE).stripTrailingZeros();
        return format(rounded, Math.max(rounded.scale(), 0));
    }

    public static String result(BigDecimal value, int scale) {
        return format(AgronomicRounding.round(value, scale), scale);
    }

    private static String format(BigDecimal value, int scale) {
        DecimalFormat format = new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(PT_BR));
        format.setMinimumFractionDigits(scale);
        format.setMaximumFractionDigits(scale);
        format.setRoundingMode(AgronomicRounding.MODE);
        return format.format(value);
    }
}
