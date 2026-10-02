package com.safralogic.backend.modules.soilanalysis.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * EXT-10: alerta quando a taxa de divergência de um laboratório passa de 20% nas últimas
 * 20 extrações. "Passa de" é estrito (20% não alarma), e com menos de 20 extrações a
 * janela não está cheia: 2 divergências em 5 laudos ainda não dizem nada do laboratório.
 */
class LabDivergenceWindowTest {

    private static List<Boolean> extractions(int divergent, int total) {
        List<Boolean> list = new ArrayList<>(Collections.nCopies(divergent, true));
        list.addAll(Collections.nCopies(total - divergent, false));
        return list;
    }

    @Test
    void aboveTwentyPercentInTwenty_alarms() {
        LabDivergenceWindow window = LabDivergenceWindow.of(extractions(5, 20));

        assertThat(window.alarming()).isTrue();
        assertThat(window.divergent()).isEqualTo(5);
        assertThat(window.total()).isEqualTo(20);
        assertThat(window.ratePercent()).isEqualTo(25);
    }

    @Test
    void exactlyTwentyPercent_doesNotAlarm() {
        assertThat(LabDivergenceWindow.of(extractions(4, 20)).alarming()).isFalse();
    }

    @Test
    void windowNotFull_doesNotAlarm() {
        assertThat(LabDivergenceWindow.of(extractions(10, 19)).alarming()).isFalse();
        assertThat(LabDivergenceWindow.of(List.of()).alarming()).isFalse();
    }

    @Test
    void sizeIsTwenty() {
        assertThat(LabDivergenceWindow.SIZE).isEqualTo(20);
    }
}
