package com.safralogic.backend.modules.reports.domain.dto;

import java.util.List;

/**
 * O que a busca do histórico pede ao banco: o texto (para o nome do arquivo) e os ids de talhão e de safra do
 * dono cujo nome casa com ele. Os ids vêm dos módulos donos; o relatório guarda só os ids.
 */
public record ReportSearchCriteria(String text, List<Long> fieldIds, List<Long> cycleIds) {
}
