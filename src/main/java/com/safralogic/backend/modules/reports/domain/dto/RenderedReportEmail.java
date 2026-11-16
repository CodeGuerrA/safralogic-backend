package com.safralogic.backend.modules.reports.domain.dto;

/** O e-mail pronto, nas duas versões que seguem juntas (multipart/alternative): HTML e texto puro. */
public record RenderedReportEmail(String subject, String html, String text) {
}
