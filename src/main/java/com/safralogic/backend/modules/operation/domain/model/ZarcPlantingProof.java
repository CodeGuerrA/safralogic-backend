package com.safralogic.backend.modules.operation.domain.model;

import java.time.LocalDateTime;

/**
 * O retrato do ZARC no plantio: o veredito da data da operação no dia em que ela foi gravada, com o decêndio, o risco
 * e a portaria da janela. A última avaliação vale. É o registro de que o técnico plantou dentro (ou fora) do
 * zoneamento, e fica mesmo que a tábua do ZARC mude depois. Os textos são os do ZARC (status IN_WINDOW,
 * OUT_OF_WINDOW, UNAVAILABLE, PLAN_MISSING): o módulo de operações não conhece o domínio do ZARC.
 */
public record ZarcPlantingProof(
        String status,
        Integer decendio,
        Integer riskPercent,
        String ordinance,
        String safra,
        Integer cultivarCycleCode,
        Integer managementLevel,
        LocalDateTime evaluatedAt) {

    public static final String OUT_OF_WINDOW = "OUT_OF_WINDOW";

    public boolean isOutOfWindow() {
        return isOutOfWindow(status);
    }

    /** A única regra de "fora da janela", para quem só tem o texto do veredito (a consulta do módulo de operações). */
    public static boolean isOutOfWindow(String status) {
        return OUT_OF_WINDOW.equals(status);
    }
}
