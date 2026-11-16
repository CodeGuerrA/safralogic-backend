package com.safralogic.backend.modules.ndvi.domain.model;

import java.time.LocalDate;
import java.util.List;

/**
 * Série de um período (uma safra, ou uma janela pedida).
 *
 * @param label         nome do período ("Safra Soja 2025/26", ou "Período atual" quando não é uma safra)
 * @param scenesTotal   imagens do período no catálogo
 * @param scenesRead    imagens lidas com sucesso (entram em {@code observations} as que têm dado no quadrado)
 * @param scenesFailed  imagens cuja leitura o provedor recusou ou que quebraram: não adianta esperar
 */
public record PeriodSeries(String label, LocalDate start, LocalDate end, List<VegetationObservation> observations,
        int scenesTotal, int scenesRead, int scenesFailed) {

    /** Imagens que ainda estão sendo lidas (ou esperam vaga): só elas fazem a série ser parcial. */
    public int scenesPending() {
        return scenesTotal - scenesRead - scenesFailed;
    }

    public boolean partial() {
        return scenesPending() > 0;
    }
}
