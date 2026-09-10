package com.safralogic.backend.modules.agrocalculator.domain.enums;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Interpretação da saturação por alumínio (m%) conforme a Tabela 4 do Boletim
 * de Pesquisa e Desenvolvimento 8 (Embrapa, 2010), adaptada de Osaki (1991).
 * A tabela publica as faixas 5-10, 10,1-20 e 20,1-45; os limites são aplicados
 * pelo teto de cada faixa.
 */
@Getter
@RequiredArgsConstructor
public enum AluminumSaturationClass {

    VERY_LOW("Muito baixo (não prejudicial)"),
    LOW("Baixo (pouco prejudicial)"),
    MEDIUM("Médio (medianamente prejudicial)"),
    HIGH("Alto (prejudicial)"),
    VERY_HIGH("Muito alto (altamente prejudicial)");

    private static final BigDecimal VERY_LOW_CEILING = new BigDecimal("5");
    private static final BigDecimal LOW_CEILING = new BigDecimal("10");
    private static final BigDecimal MEDIUM_CEILING = new BigDecimal("20");
    private static final BigDecimal HIGH_CEILING = new BigDecimal("45");

    private final String description;

    public static AluminumSaturationClass of(BigDecimal aluminumSaturation) {
        if (aluminumSaturation == null) {
            return null;
        }
        if (aluminumSaturation.compareTo(VERY_LOW_CEILING) < 0) {
            return VERY_LOW;
        }
        if (aluminumSaturation.compareTo(LOW_CEILING) <= 0) {
            return LOW;
        }
        if (aluminumSaturation.compareTo(MEDIUM_CEILING) <= 0) {
            return MEDIUM;
        }
        if (aluminumSaturation.compareTo(HIGH_CEILING) <= 0) {
            return HIGH;
        }
        return VERY_HIGH;
    }
}
