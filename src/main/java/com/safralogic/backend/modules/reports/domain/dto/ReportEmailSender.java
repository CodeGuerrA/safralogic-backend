package com.safralogic.backend.modules.reports.domain.dto;

/** Quem escreve: o técnico logado. O e-mail pode faltar no token. */
public record ReportEmailSender(String name, String email) {
}
