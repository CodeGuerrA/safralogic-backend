package com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation;

import static com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation.MarkdownFormat.NOT_AVAILABLE;
import static com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation.MarkdownFormat.plain;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilCalculationHistoryItem;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.NameRefs;

/**
 * Monta, em Markdown, o histórico de cálculos gravados de um talhão: o mais recente primeiro, com o método, a origem
 * dos teores e o resultado. Os rótulos e as unidades do resultado já vêm em português do módulo de cálculos (a mesma
 * tradução do PDF e do CSV): aqui nunca aparece o nome técnico de uma chave.
 */
@Component
public class CalculationHistoryFormatter {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final int RESULT_VALUES_SHOWN = 6;

    public String history(String fieldName, List<SoilCalculationHistoryItem> items) {
        String name = plain(fieldName);
        if (items.isEmpty()) {
            // O talhão existe: a resposta diz que não há cálculo e o que pedir, nunca a escolha do talhão de novo.
            return NameRefs.named("O talhão", name)
                    + " ainda não tem cálculos salvos. Para fazer o primeiro, peça, por exemplo: "
                    + "\"Quanto de calcário " + NameRefs.named("no talhão", name) + "?\"";
        }
        StringBuilder text = new StringBuilder("## Histórico de cálculos — ").append(name).append("\n");
        for (SoilCalculationHistoryItem item : items) {
            text.append("\n**").append(plain(item.methodName())).append("**, ")
                    .append(item.createdAt() == null ? NOT_AVAILABLE : item.createdAt().format(DATE_TIME))
                    .append(item.generatedAutomatically() ? " (gerado pelo diagnóstico automático do laudo)" : "")
                    .append("\n\n");
            text.append("Fórmula: ").append(plain(item.formula())).append(". Fonte: ").append(plain(item.source()))
                    .append(".\n");
            if (item.reportOrigin() != null) {
                text.append("Teores de: ").append(plain(item.reportOrigin())).append(".\n");
            }
            if (!item.results().isEmpty()) {
                text.append("Resultado: ").append(results(item.results())).append(".\n");
            }
        }
        return text.toString();
    }

    private static String results(List<SoilCalculationHistoryItem.ResultValue> values) {
        return values.stream().limit(RESULT_VALUES_SHOWN).map(CalculationHistoryFormatter::result)
                .collect(Collectors.joining("; "));
    }

    private static String result(SoilCalculationHistoryItem.ResultValue value) {
        String unit = value.unit() == null || value.unit().isBlank() ? "" : " " + plain(value.unit());
        return plain(value.label()) + ": " + plain(value.text()) + unit;
    }
}
