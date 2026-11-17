package com.safralogic.backend.modules.zarc.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.zarc.domain.dto.PlantingEvaluation;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingEvaluationStatus;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingWindowStatus;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow.CropWindows;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow.CycleWindow;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow.SoilSource;

class FieldPlantingWindowEvaluateTest {

    /** Grupo 20: 30% no decêndio 29 (11 a 20 de outubro) e 20% no 30 (21 a 31 de outubro); o resto é 0. */
    private static FieldPlantingWindow window() {
        List<RiskLevel> risks = new ArrayList<>();
        for (int i = 1; i <= 36; i++) {
            risks.add(i == 29 ? RiskLevel.RISK_30 : i == 30 ? RiskLevel.RISK_20 : RiskLevel.NONE);
        }
        return new FieldPlantingWindow(PlantingWindowStatus.AVAILABLE, "Soja",
                new ZarcMunicipality(3170206L, "Uberlândia", "MG"), SoilSource.LAB_REPORT,
                List.of(new CropWindows(ZarcCrop.SOYBEAN, "2026/2027", "Port.398_de_11-11-2026", SoilGroup.AD3, 1,
                        List.of(1, 2, 3, 4), true, List.of(new CycleWindow(20, "Grupo I", risks)))),
                List.of(SoilGroup.AD3), PlantingManagement.SEQUEIRO, List.of(PlantingManagement.SEQUEIRO), null);
    }

    @Test
    @DisplayName("Data num decêndio com risco: IN_WINDOW com o risco, a portaria, o NM e se ele foi assumido")
    void evaluate_dateDentroDaWindow_retornaInWindow() {
        PlantingEvaluation result = window().evaluate(LocalDate.of(2026, 10, 15), 20);

        assertEquals(PlantingEvaluationStatus.IN_WINDOW, result.status());
        assertEquals(29, result.decendio());
        assertEquals(30, result.riskPercent());
        assertEquals("Port.398_de_11-11-2026", result.ordinance());
        assertEquals("2026/2027", result.safra());
        assertEquals(20, result.cultivarCycleCode());
        assertEquals("SEQUEIRO", result.management());
        assertEquals(1, result.managementLevel());
        assertEquals(true, result.managementLevelAssumed());
        assertNull(result.reason());
    }

    @Test
    @DisplayName("Data num decêndio sem indicação (risco 0): OUT_OF_WINDOW, com decêndio e risco 0")
    void evaluate_dateForaDaWindow_retornaOutOfWindow() {
        PlantingEvaluation result = window().evaluate(LocalDate.of(2026, 1, 5), 20);

        assertEquals(PlantingEvaluationStatus.OUT_OF_WINDOW, result.status());
        assertEquals(1, result.decendio());
        assertEquals(0, result.riskPercent());
    }

    @Test
    @DisplayName("Janela sem dado: UNAVAILABLE com o motivo da janela, sem decêndio nem risco")
    void evaluate_semWindow_retornaUnavailable() {
        FieldPlantingWindow without = FieldPlantingWindow.without(PlantingWindowStatus.MUNICIPALITY_NOT_FOUND, "Soja",
                null, List.of());

        PlantingEvaluation result = without.evaluate(LocalDate.of(2026, 10, 15), 20);

        assertEquals(PlantingEvaluationStatus.UNAVAILABLE, result.status());
        assertEquals(PlantingWindowStatus.MUNICIPALITY_NOT_FOUND, result.reason());
        assertNull(result.decendio());
        assertNull(result.riskPercent());
    }

    @Test
    @DisplayName("Grupo de cultivar que a janela não tem: UNAVAILABLE com CYCLE_NOT_IN_WINDOW")
    void evaluate_cycleForaDaWindow_retornaCycleNotInWindow() {
        PlantingEvaluation result = window().evaluate(LocalDate.of(2026, 10, 15), 26);

        assertEquals(PlantingEvaluationStatus.UNAVAILABLE, result.status());
        assertEquals(PlantingWindowStatus.CYCLE_NOT_IN_WINDOW, result.reason());
        assertEquals(26, result.cultivarCycleCode());
    }
}
