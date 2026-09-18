package com.safralogic.backend.modules.agrocalculator.domain.enums;

import java.math.BigDecimal;

import lombok.Getter;

/**
 * Faixa adequada de cada indicador do balanço de cátions, com limites
 * inclusivos. Fonte única: LOPES & GUILHERME, Interpretação de análise de
 * solo: conceitos e aplicações (Boletim Técnico 2, ANDA, ed. rev. 2004).
 *
 * As participações na CTC a pH 7,0 vêm do "balanço teórico ideal" do texto
 * (Ca 60-70%, Mg 10-20%, K 2-5%). As relações vêm da coluna "Adequado" da
 * Tabela 5A do anexo (adaptada de Sousa & Lobato, 2002): abaixo dela caem os
 * níveis "Baixo" e "Médio" da tabela; acima, o "Alto".
 */
@Getter
public enum CationBalanceRange {

    CALCIUM_MAGNESIUM_RATIO("2", "10"),
    CALCIUM_POTASSIUM_RATIO("15", "25"),
    MAGNESIUM_POTASSIUM_RATIO("5", "15"),
    CALCIUM_PLUS_MAGNESIUM_POTASSIUM_RATIO("20", "30"),
    CALCIUM_SATURATION("60", "70"),
    MAGNESIUM_SATURATION("10", "20"),
    POTASSIUM_SATURATION("2", "5");

    private final BigDecimal lowerBound;
    private final BigDecimal upperBound;

    CationBalanceRange(String lowerBound, String upperBound) {
        this.lowerBound = new BigDecimal(lowerBound);
        this.upperBound = new BigDecimal(upperBound);
    }

    public CationBalanceClass classify(BigDecimal value) {
        if (value.compareTo(lowerBound) < 0) {
            return CationBalanceClass.BELOW_RANGE;
        }
        if (value.compareTo(upperBound) > 0) {
            return CationBalanceClass.ABOVE_RANGE;
        }
        return CationBalanceClass.ADEQUATE;
    }
}
