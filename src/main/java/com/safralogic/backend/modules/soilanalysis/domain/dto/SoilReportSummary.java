package com.safralogic.backend.modules.soilanalysis.domain.dto;

/** O laudo de solo como quem o consulta de fora do módulo o enxerga: o id e o talhão do laudo, sem a entidade. */
public record SoilReportSummary(Long reportId, Long fieldId) {
}
