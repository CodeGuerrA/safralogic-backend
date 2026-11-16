package com.safralogic.backend.modules.reports.domain.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Tudo o que o e-mail do relatório mostra. É o único modelo da prévia e do envio: os dois chamam a mesma
 * porta com este registro, e por isso o que se vê na prévia é o que o produtor recebe.
 *
 * <p>{@code fieldName} é nulo no relatório sem talhão: a linha some do e-mail. {@code senderEmail} pode ser nulo (token sem e-mail): o e-mail sai sem Reply-To e sem a linha de e-mail
 * na assinatura.
 */
public record ReportEmailContent(
        String recipientName,
        String recipientEmail,
        String subject,
        String message,
        String senderName,
        String senderEmail,
        String reportTypeLabel,
        String fieldName,
        String farmName,
        LocalDate reportDate,
        String attachmentFileName,
        long attachmentSizeBytes,
        List<ReportHighlight> highlights) {
}
