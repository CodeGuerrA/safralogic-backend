package com.safralogic.backend.modules.reports.domain.dto;

/** Um número ou fato do relatório que vai no corpo do e-mail, em rótulo e valor ("Visitas no período", "4"). */
public record ReportHighlight(String label, String value) {
}
