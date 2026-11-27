package com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.MonthDay;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.zarc.domain.dto.PlantingWindowSummary;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingWindowStatus;

/** A janela de plantio do ZARC em Markdown: os períodos e o risco de cada um, ou o que falta para montá-la. */
class PlantingWindowFormatterTest {

    private final PlantingWindowFormatter formatter = new PlantingWindowFormatter();

    private static PlantingWindowSummary window(PlantingWindowSummary.Cycle... cycles) {
        PlantingWindowSummary.Crop crop = new PlantingWindowSummary.Crop("Soja", "2026/2027", "Portaria SPA 123", "AD3",
                1, true, List.of(cycles));
        return new PlantingWindowSummary(PlantingWindowStatus.AVAILABLE, "Soja", "Rio Verde/GO", "LAB_REPORT",
                "SEQUEIRO", List.of(crop));
    }

    @Test
    void window_listsEveryPeriodWithItsRisk() {
        String text = formatter.window("Talhão 1", window(new PlantingWindowSummary.Cycle(21, "Grupo II", List.of(
                new PlantingWindowSummary.Period(MonthDay.of(9, 21), MonthDay.of(10, 10), 20),
                new PlantingWindowSummary.Period(MonthDay.of(10, 11), MonthDay.of(10, 20), 30)))));

        assertThat(text).contains("Janela de plantio do ZARC", "Talhão 1", "Rio Verde/GO", "sequeiro",
                "calculado do laudo", "### Soja, safra 2026/2027 (Portaria SPA 123)", "AD3", "NM1", "assumido",
                "**Grupo II**", "| 21/09 a 10/10 | 20% |", "| 11/10 a 20/10 | 30% |", "Fonte: Tábua de Risco do ZARC");
    }

    @Test
    void window_aCycleWithoutPeriods_saysThereIsNoIndication() {
        String text = formatter.window("Talhão 1", window(new PlantingWindowSummary.Cycle(21, "Grupo II", List.of())));

        assertThat(text).contains("Sem indicação de plantio neste grupo de ciclo.");
    }

    @Test
    void window_withoutData_saysWhatIsMissing() {
        String text = formatter.window("Talhão 1", new PlantingWindowSummary(PlantingWindowStatus.CROP_NOT_SET, null,
                null, null, null, List.of()));

        assertThat(text).contains("Não consegui montar a janela de plantio", "Talhão 1", "cultura informada");
    }
}
