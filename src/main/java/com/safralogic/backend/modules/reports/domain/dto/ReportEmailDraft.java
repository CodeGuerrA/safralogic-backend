package com.safralogic.backend.modules.reports.domain.dto;

/** O que a tela mostra antes de escrever: para quem vai e o que segue anexado. */
public record ReportEmailDraft(String recipientName, String recipientEmail, String attachmentFileName,
        long attachmentSizeBytes, String farmName, String fieldName) {
}
