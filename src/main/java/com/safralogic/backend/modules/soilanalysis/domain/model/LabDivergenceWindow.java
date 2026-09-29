package com.safralogic.backend.modules.soilanalysis.domain.model;

import java.util.List;

/**
 * Quanto um laboratório tem saído com leitura suspeita nas últimas extrações (EXT-10):
 * uma extração é divergente quando alguma camada ficou DIVERGENT ou OUT_OF_RANGE.
 * Alarma quando a taxa passa de 20% com a janela cheia (20 extrações): com menos, um
 * layout novo em 2 laudos ainda não diz nada do laboratório.
 *
 * @param divergent extrações divergentes na janela
 * @param total extrações na janela
 */
public record LabDivergenceWindow(int divergent, int total) {

    /** Tamanho da janela: as últimas 20 extrações do laboratório. */
    public static final int SIZE = 20;
    private static final int THRESHOLD_PERCENT = 20;

    /** @param recentDivergence uma entrada por extração, true quando divergente */
    public static LabDivergenceWindow of(List<Boolean> recentDivergence) {
        int divergent = (int) recentDivergence.stream().filter(Boolean.TRUE::equals).count();
        return new LabDivergenceWindow(divergent, recentDivergence.size());
    }

    /** Estritamente acima de 20%, e só com a janela cheia; conta em inteiros, sem arredondar. */
    public boolean alarming() {
        return total >= SIZE && divergent * 100 > THRESHOLD_PERCENT * total;
    }

    /** Taxa inteira para o log (25 = 25%). */
    public int ratePercent() {
        return total == 0 ? 0 : divergent * 100 / total;
    }
}
