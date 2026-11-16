package com.safralogic.backend.modules.reports.application.service;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.reports.domain.dto.RenderedReportEmail;
import com.safralogic.backend.modules.reports.domain.dto.ReportEmailContent;
import com.safralogic.backend.modules.reports.domain.dto.ReportEmailDelivery;
import com.safralogic.backend.modules.reports.domain.dto.ReportEmailSender;
import com.safralogic.backend.modules.reports.domain.dto.ReportEmailTarget;
import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.port.ReportEmailPort;

import lombok.RequiredArgsConstructor;

/**
 * Monta o conteúdo do e-mail (a mesma montagem para a prévia e para o envio, então o que a pessoa vê é o que o
 * produtor recebe) e o entrega à porta de e-mail. A data sem relatório datado vem do relógio do sistema, na
 * zona do negócio.
 */
@Service
@RequiredArgsConstructor
public class ReportEmailComposer {

    private final ReportEmailSummaryService summaryService;
    private final ReportEmailPort emailPort;
    private final Clock clock;

    public RenderedReportEmail preview(ReportEmailTarget target, String subject, String message,
            ReportEmailSender sender, String userId) {
        return emailPort.render(content(target, subject, message, sender, userId));
    }

    public ReportEmailDelivery send(ReportEmailTarget target, String subject, String message,
            ReportEmailSender sender, String userId, byte[] pdf) {
        ReportEmailContent content = content(target, subject, message, sender, userId);
        emailPort.send(content, pdf);
        return new ReportEmailDelivery(content.recipientName(), content.recipientEmail());
    }

    private ReportEmailContent content(ReportEmailTarget target, String subject, String message,
            ReportEmailSender sender, String userId) {
        Report report = target.report();
        LocalDate date = report.getCreatedAt() == null ? LocalDate.now(clock) : report.getCreatedAt().toLocalDate();
        return new ReportEmailContent(target.recipientName(), target.recipientEmail(), subject, message,
                sender.name(), sender.email(), report.getType().getLabel(), target.fieldName(), target.farmName(),
                date, report.getFileName(), target.attachmentSizeBytes(),
                summaryService.highlights(report, userId));
    }
}
