package com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation;

import static com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation.MarkdownFormat.plain;
import static com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation.MarkdownFormat.row;

import java.time.format.DateTimeFormatter;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.agent.tools.NameRefs;
import com.safralogic.backend.modules.zarc.domain.dto.PlantingWindowSummary;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingWindowStatus;

/**
 * Monta, em Markdown, a janela de plantio inteira do ZARC de um talhão: por cultura e grupo de ciclo, os períodos com
 * indicação e o risco de cada um. Os períodos chegam prontos do módulo do ZARC; aqui só se formata, e todo texto vindo
 * do banco entra como texto puro.
 */
@Component
public class PlantingWindowFormatter {

    private static final DateTimeFormatter DAY_MONTH = DateTimeFormatter.ofPattern("dd/MM");

    public String window(String fieldName, PlantingWindowSummary window) {
        String name = plain(fieldName);
        if (window.status() != PlantingWindowStatus.AVAILABLE) {
            return "Não consegui montar a janela de plantio " + NameRefs.named("do talhão", name) + ": "
                    + PlantingWindowCauses.of(window.status()) + ".";
        }
        StringBuilder text = new StringBuilder("## Janela de plantio do ZARC — ").append(name).append("\n\n");
        text.append("Município: ").append(plain(window.municipality())).append(". Manejo: ")
                .append(management(window.management())).append(". Solo ").append(soilSource(window.soilSource()))
                .append(".\n");
        for (PlantingWindowSummary.Crop crop : window.crops()) {
            text.append("\n### ").append(plain(crop.name())).append(", safra ").append(plain(crop.season()))
                    .append(" (").append(plain(crop.ordinance())).append(")\n\n");
            text.append("Grupo de solo ").append(plain(crop.soilLabel()));
            if (crop.managementLevel() != null) {
                text.append(", nível de manejo NM").append(crop.managementLevel())
                        .append(crop.managementLevelAssumed() ? " (assumido: o mais restritivo, padrão do programa)" : "");
            }
            text.append(".\n");
            for (PlantingWindowSummary.Cycle cycle : crop.cycles()) {
                text.append("\n**").append(plain(cycle.label())).append("**\n\n");
                if (cycle.periods().isEmpty()) {
                    text.append("Sem indicação de plantio neste grupo de ciclo.\n");
                    continue;
                }
                text.append("| Período | Risco de perda |\n|---|---|\n");
                for (PlantingWindowSummary.Period period : cycle.periods()) {
                    row(text, period.from().format(DAY_MONTH) + " a " + period.to().format(DAY_MONTH),
                            period.riskPercent() + "%");
                }
            }
        }
        text.append("\nFonte: Tábua de Risco do ZARC, dados abertos do MAPA. Os períodos seguem os decêndios da tábua.");
        return text.toString().trim();
    }

    private static String management(String management) {
        return "IRRIGADO".equals(management) ? "irrigado" : "sequeiro";
    }

    private static String soilSource(String source) {
        return switch (source == null ? "" : source) {
            case "LAB_REPORT" -> "calculado do laudo";
            case "INFORMED" -> "informado";
            case "SAVED" -> "salvo no talhão";
            default -> "do talhão";
        };
    }
}
