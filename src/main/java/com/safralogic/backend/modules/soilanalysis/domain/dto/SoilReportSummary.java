package com.safralogic.backend.modules.soilanalysis.domain.dto;

import java.time.LocalDate;

/**
 * O laudo de solo como quem o consulta de fora do módulo o enxerga: o id, o talhão, o nome do arquivo e as duas
 * datas, sem a entidade.
 *
 * {@code reportDate} é o dia que o laboratório imprimiu no laudo (lido do PDF); fica nulo quando o PDF não traz a
 * data ou a leitura não a entendeu. {@code uploadedAt} é o dia do envio. A data que ordena os laudos é a do laudo,
 * porque o PDF de uma análise antiga enviado hoje não é o laudo mais recente; sem ela, vale o dia do envio.
 */
public record SoilReportSummary(Long reportId, Long fieldId, String fileName, LocalDate reportDate,
        LocalDate uploadedAt) {

    public SoilReportSummary(Long reportId, Long fieldId) {
        this(reportId, fieldId, null, null, null);
    }

    /** A data pela qual o laudo se ordena: a do laudo ou, sem ela, a do envio; nula só se nenhuma existe. */
    public LocalDate effectiveDate() {
        return reportDate != null ? reportDate : uploadedAt;
    }
}
