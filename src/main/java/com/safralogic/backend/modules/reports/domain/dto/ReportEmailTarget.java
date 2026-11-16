package com.safralogic.backend.modules.reports.domain.dto;

import com.safralogic.backend.modules.reports.domain.entity.Report;

/**
 * O que o envio precisa saber do relatório, já conferido para o usuário: o relatório pronto, os nomes que o
 * e-mail mostra, o destinatário (o produtor dono) e o tamanho do PDF arquivado, dentro do limite do e-mail.
 */
public record ReportEmailTarget(Report report, String farmName, String fieldName, String recipientName,
        String recipientEmail, long attachmentSizeBytes) {
}
