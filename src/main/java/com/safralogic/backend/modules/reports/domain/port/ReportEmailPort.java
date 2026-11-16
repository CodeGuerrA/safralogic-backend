package com.safralogic.backend.modules.reports.domain.port;

import com.safralogic.backend.modules.reports.domain.dto.RenderedReportEmail;
import com.safralogic.backend.modules.reports.domain.dto.ReportEmailContent;

/**
 * Saída do envio do relatório por e-mail. Prévia e envio usam o mesmo {@code render}: o que a pessoa vê é o
 * que o produtor recebe.
 */
public interface ReportEmailPort {

    RenderedReportEmail render(ReportEmailContent content);

    /** Envia o e-mail renderizado com o PDF anexado; falha de envio sobe como exceção. */
    void send(ReportEmailContent content, byte[] pdf);
}
