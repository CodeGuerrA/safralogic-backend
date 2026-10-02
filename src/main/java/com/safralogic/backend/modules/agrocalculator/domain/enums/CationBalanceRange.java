package com.safralogic.backend.modules.agrocalculator.domain.enums;

import java.math.BigDecimal;

import lombok.Getter;

/**
 * Faixa adequada de cada indicador do balanço de cátions, com limites
 * inclusivos. Fonte única: LOPES & GUILHERME, Interpretação de análise de
 * solo: conceitos e aplicações (Boletim Técnico 2, ANDA, ed. rev. 2004).
 *
 * As participações na CTC a pH 7,0 vêm do "balanço teórico ideal" do texto
 * (Ca 60-70%, Mg 10-20%, K 2-5%); a do K também pela Tabela 5A (2 a 3%). As relações vêm da coluna "Adequado" da
 * Tabela 5A do anexo (adaptada de Sousa & Lobato, 2002): abaixo dela caem os
 * níveis "Baixo" e "Médio" da tabela; acima, o "Alto".
 */
@Getter
public enum CationBalanceRange {

    CALCIUM_MAGNESIUM_RATIO("2", "10", Sources.TABLE_5A),
    CALCIUM_POTASSIUM_RATIO("15", "25", Sources.TABLE_5A),
    MAGNESIUM_POTASSIUM_RATIO("5", "15", Sources.TABLE_5A),
    CALCIUM_PLUS_MAGNESIUM_POTASSIUM_RATIO("20", "30", Sources.TABLE_5A),
    CALCIUM_SATURATION("60", "70", Sources.IDEAL_BALANCE),
    MAGNESIUM_SATURATION("10", "20", Sources.IDEAL_BALANCE),
    POTASSIUM_SATURATION("2", "5", Sources.IDEAL_BALANCE),
    /**
     * Mesma participação do K pela Tabela 5A (Cerrado): Médio 1 a 2, Adequado 2 a 3,
     * Alto > 3. O boletim traz as duas faixas, e a tela mostra as duas.
     */
    POTASSIUM_SATURATION_CERRADO("2", "3", Sources.TABLE_5A);

    /** Classe aninhada: os textos são usados pelas constantes e inicializados antes delas. */
    private static final class Sources {
        static final String TABLE_5A = "ANDA, Boletim Técnico 2 (2004), Tabela 5A";
        static final String IDEAL_BALANCE = "ANDA, Boletim Técnico 2 (2004), balanço teórico ideal";
    }

    private final BigDecimal lowerBound;
    private final BigDecimal upperBound;
    /** Ponteiro curto da fonte da faixa, exibido junto da classificação e na fita. */
    private final String reference;

    CationBalanceRange(String lowerBound, String upperBound, String reference) {
        this.lowerBound = new BigDecimal(lowerBound);
        this.upperBound = new BigDecimal(upperBound);
        this.reference = reference;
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
