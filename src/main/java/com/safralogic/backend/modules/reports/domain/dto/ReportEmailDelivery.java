package com.safralogic.backend.modules.reports.domain.dto;

/** Quem recebeu, para a confirmação na tela. */
public record ReportEmailDelivery(String recipientName, String recipientEmail) {
}
