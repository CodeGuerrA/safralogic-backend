package com.safralogic.backend.modules.alert.domain.service;

import java.time.LocalDate;

/**
 * Quando um laudo de solo deixa de valer para decidir calagem e adubação.
 *
 * O prazo é de configuração e o padrão (24 meses) vem da fonte primária: o Manual de Adubação e de Calagem
 * para os Estados do RS e de SC (10ª ed., 2004) manda reamostrar "após cada dois ou três cultivos" e, em
 * plantio direto, a cada três anos; o Boletim 100 do IAC (3ª ed., 2022) pede amostragem anual na camada de
 * 0 a 20 cm e a cada dois anos na de 20 a 40 cm. Dois anos é o ponto onde as duas fontes já pedem coleta.
 */
public class SoilReportExpiryPolicy implements SoilReportExpiryRule {

    private final int maxAgeMonths;

    public SoilReportExpiryPolicy(int maxAgeMonths) {
        if (maxAgeMonths < 1) {
            throw new IllegalArgumentException("maxAgeMonths must be at least 1");
        }
        this.maxAgeMonths = maxAgeMonths;
    }

    /** Vencido no dia em que se completam os meses de prazo: laudo de 10/03/2024 vence em 10/03/2026. */
    @Override
    public boolean isExpired(LocalDate reportDate, LocalDate today) {
        return !today.isBefore(reportDate.plusMonths(maxAgeMonths));
    }

    @Override
    public int maxAgeMonths() {
        return maxAgeMonths;
    }
}
