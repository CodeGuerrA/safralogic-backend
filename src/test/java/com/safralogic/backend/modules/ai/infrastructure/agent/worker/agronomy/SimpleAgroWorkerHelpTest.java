package com.safralogic.backend.modules.ai.infrastructure.agent.worker.agronomy;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.annotation.Tool;

import com.safralogic.backend.modules.ai.infrastructure.agent.tools.agronomy.SoilCalculationTools;

/**
 * "Quais cálculos você faz?" responde com os cálculos que o especialista do solo tem de verdade: uma ferramenta de
 * cálculo nova que não entre na ajuda reprova aqui, em vez de a pessoa nunca saber que ela existe.
 */
class SimpleAgroWorkerHelpTest {

    /** Cada ferramenta de cálculo do solo e como a ajuda a chama. */
    private static final Map<String, String> HELP_LINE_OF_TOOL = Map.of(
            "interpretSoilLayer", "- **Interpretação do solo:**",
            "recommendFertilization", "- **Adubação:**",
            "calculateLiming", "- **Calagem:**",
            "calculateGypsum", "- **Gessagem:**",
            "evaluatePlantingDate", "- **Data de plantio:**");

    @Test
    void calculationsAnswer_listsEverySoilCalculationToolAndNothingElse() {
        var tools = Arrays.stream(SoilCalculationTools.class.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(Tool.class))
                .map(method -> method.getName())
                .collect(Collectors.toSet());

        assertThat(HELP_LINE_OF_TOOL.keySet()).isEqualTo(tools);
        assertThat(SimpleAgroWorker.SYSTEM_PROMPT).contains(HELP_LINE_OF_TOOL.values());
    }
}
