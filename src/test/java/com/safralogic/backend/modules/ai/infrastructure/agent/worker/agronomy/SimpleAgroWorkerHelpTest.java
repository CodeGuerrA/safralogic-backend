package com.safralogic.backend.modules.ai.infrastructure.agent.worker.agronomy;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.annotation.Tool;

import com.safralogic.backend.modules.ai.infrastructure.agent.tools.agronomy.SoilCalculationTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.alert.AlertTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.inventory.InventoryTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.OperationCompletionTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.OperationCostLookupTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.OperationCostTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.weather.WeatherTools;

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

    /**
     * Cada ferramenta do assistente que opera o campo (concluir, custo, alertas, clima, estoque) e a linha da ajuda
     * que a apresenta, com um exemplo de pedido: o que o assistente faz e a ajuda não diz, a pessoa nunca descobre.
     */
    private static final Map<String, String> HELP_ROW_OF_FIELD_TOOL = Map.of(
            "OperationCompletionTools.finalizeOperation", "| Concluir operação |",
            "OperationCostTools.registerOperationCost", "| Custo da operação |",
            "OperationCostLookupTools.listOperationsWithoutCost", "| Custo da operação |",
            "AlertTools.listAlerts", "| Alertas |",
            "AlertTools.countUnreadAlerts", "| Alertas |",
            "WeatherTools.assessOperationWeatherRisk", "| Clima |",
            "WeatherTools.getFarmForecast", "| Clima |",
            "InventoryTools.listInventoryItems", "| Estoque |",
            "InventoryTools.listStockMovements", "| Estoque |");

    @Test
    void helpTable_hasARowWithAnExampleForEveryNewFieldTool() {
        var toolsOfTheClasses = Stream.of(OperationCompletionTools.class, OperationCostTools.class, OperationCostLookupTools.class, AlertTools.class, WeatherTools.class,
                InventoryTools.class)
                .flatMap(type -> Arrays.stream(type.getDeclaredMethods())
                        .filter(method -> method.isAnnotationPresent(Tool.class))
                        .map(method -> type.getSimpleName() + "." + method.getName()))
                .collect(Collectors.toSet());

        assertThat(HELP_ROW_OF_FIELD_TOOL.keySet()).isEqualTo(toolsOfTheClasses);
        for (String row : HELP_ROW_OF_FIELD_TOOL.values()) {
            String line = SimpleAgroWorker.SYSTEM_PROMPT.lines().map(String::strip)
                    .filter(candidate -> candidate.startsWith(row)).findFirst().orElse("");
            assertThat(line).as("linha da ajuda %s", row).isNotEmpty().contains("\"");
        }
    }
}
