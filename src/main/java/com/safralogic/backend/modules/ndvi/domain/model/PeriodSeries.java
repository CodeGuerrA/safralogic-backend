package com.safralogic.backend.modules.ndvi.domain.model;

import java.time.LocalDate;
import java.util.List;

/**
 * Série de um período (uma safra, ou uma janela pedida).
 *
 * @param label        nome do período ("Soja 2025/26")
 * @param scenesTotal  imagens do período no catálogo
 * @param scenesRead   imagens já lidas; menor que o total enquanto a leitura está em andamento
 */
public record PeriodSeries(String label, LocalDate start, LocalDate end, List<VegetationObservation> observations,
        int scenesTotal, int scenesRead) {

    public boolean partial() {
        return scenesRead < scenesTotal;
    }
}
