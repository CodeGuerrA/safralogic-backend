package com.safralogic.backend.modules.reports.api.dto;

import com.safralogic.backend.modules.reports.domain.dto.RenderedReportEmail;

/** O e-mail exatamente como será enviado: o HTML da prévia é o mesmo do envio. */
public record ReportEmailPreviewResponse(String subject, String html, String text) {

    public static ReportEmailPreviewResponse from(RenderedReportEmail email) {
        return new ReportEmailPreviewResponse(email.subject(), email.html(), email.text());
    }
}
