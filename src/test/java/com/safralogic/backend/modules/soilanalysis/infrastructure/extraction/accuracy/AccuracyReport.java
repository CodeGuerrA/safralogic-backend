package com.safralogic.backend.modules.soilanalysis.infrastructure.extraction.accuracy;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.safralogic.backend.modules.soilanalysis.infrastructure.extraction.accuracy.ExtractionAccuracy.FieldCheck;
import com.safralogic.backend.modules.soilanalysis.infrastructure.extraction.accuracy.ExtractionAccuracy.FieldGroup;

/**
 * Acurácia por grupo de campos e por laudo, com as metas do card (EXT-04): ≥ 95 % nos
 * teores de cátions e 100 % nas unidades. Os demais grupos são medidos e relatados, sem
 * meta ainda.
 */
public record AccuracyReport(List<FieldCheck> checks) {

    private static final BigDecimal CATIONS_TARGET = new BigDecimal("95.0");
    private static final BigDecimal UNITS_TARGET = new BigDecimal("100.0");

    public static AccuracyReport of(List<FieldCheck> checks) {
        return new AccuracyReport(List.copyOf(checks));
    }

    /** Porcentagem de campos certos do grupo, com uma casa; nula quando o grupo não tem campo. */
    public BigDecimal accuracy(FieldGroup group) {
        return percent(checks.stream().filter(check -> check.group() == group).toList());
    }

    public Map<FieldGroup, BigDecimal> byGroup() {
        Map<FieldGroup, BigDecimal> result = new EnumMap<>(FieldGroup.class);
        for (FieldGroup group : FieldGroup.values()) {
            result.put(group, accuracy(group));
        }
        return result;
    }

    /** Acurácia de cada laudo, na ordem do manifesto. */
    public Map<String, BigDecimal> byCase() {
        return checks.stream().collect(Collectors.groupingBy(FieldCheck::caseId,
                LinkedHashMap::new, Collectors.collectingAndThen(Collectors.toList(), AccuracyReport::percent)));
    }

    public boolean meetsTargets() {
        BigDecimal cations = accuracy(FieldGroup.CATIONS);
        BigDecimal units = accuracy(FieldGroup.UNITS);
        return cations != null && units != null && cations.compareTo(CATIONS_TARGET) >= 0
                && units.compareTo(UNITS_TARGET) >= 0;
    }

    public List<FieldCheck> errors() {
        return checks.stream().filter(check -> !check.correct()).toList();
    }

    /** O relatório em Markdown: metas, grupos, laudos e cada campo errado. */
    public String toMarkdown(String model) {
        StringBuilder text = new StringBuilder("# Acurácia da leitura de laudos (EXT-04)\n\n")
                .append("Modelo: `").append(model).append("`. Campos conferidos: ").append(checks.size())
                .append(". Metas: teores de cátions ≥ 95 % e unidades 100 % — ")
                .append(meetsTargets() ? "**atingidas**" : "**não atingidas**").append(".\n\n")
                .append("| Grupo | Acurácia |\n|---|---|\n");
        byGroup().forEach((group, value) -> text.append("| ").append(group).append(" | ")
                .append(value == null ? "—" : value + " %").append(" |\n"));
        text.append("\n| Laudo | Acurácia |\n|---|---|\n");
        byCase().forEach((id, value) -> text.append("| ").append(id).append(" | ").append(value).append(" % |\n"));
        text.append("\n## Campos errados\n\n");
        if (errors().isEmpty()) {
            text.append("Nenhum.\n");
        } else {
            text.append("| Laudo | Linha | Campo | Esperado | Lido |\n|---|---|---|---|---|\n");
            errors().forEach(error -> text.append("| ").append(error.caseId()).append(" | ")
                    .append(error.layer() + 1).append(" | ").append(error.field()).append(" | ")
                    .append(error.expected()).append(" | ").append(error.actual()).append(" |\n"));
        }
        return text.toString();
    }

    private static BigDecimal percent(List<FieldCheck> group) {
        if (group.isEmpty()) {
            return null;
        }
        long correct = group.stream().filter(FieldCheck::correct).count();
        return BigDecimal.valueOf(correct * 100L).divide(BigDecimal.valueOf(group.size()), 1, RoundingMode.HALF_EVEN);
    }
}
