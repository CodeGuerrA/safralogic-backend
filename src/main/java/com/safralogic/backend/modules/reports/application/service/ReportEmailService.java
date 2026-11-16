package com.safralogic.backend.modules.reports.application.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.LocalDate;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.producer.application.facade.ProducerModuleFacade;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.reports.application.exception.ProducerEmailMissingException;
import com.safralogic.backend.modules.reports.application.exception.ReportNotAvailableException;
import com.safralogic.backend.modules.reports.application.exception.ReportNotFoundException;
import com.safralogic.backend.modules.reports.domain.dto.RenderedReportEmail;
import com.safralogic.backend.modules.reports.domain.dto.ReportEmailContent;
import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;
import com.safralogic.backend.modules.reports.domain.port.ReportEmailPort;
import com.safralogic.backend.modules.reports.domain.port.ReportFindPort;
import com.safralogic.backend.modules.storage.domain.port.StorageReadPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Envio do relatório ao produtor por e-mail. O destinatário nunca vem do cliente: sai do cadastro do produtor
 * dono do relatório, depois de conferir, pelo usuário logado, o relatório, a fazenda e o produtor (um elo
 * alheio é 404). Assim a rota não serve de relé para mandar e-mail a endereço escolhido por quem chama.
 *
 * <p>O PDF é o que já foi gerado e arquivado; aqui ele só é lido do storage e anexado.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportEmailService {

    private final ReportFindPort reportFindPort;
    private final FarmModuleFacade farmFacade;
    private final FieldModuleFacade fieldFacade;
    private final ProducerModuleFacade producerFacade;
    private final StorageReadPort storageReadPort;
    private final ReportEmailPort emailPort;
    private final ReportEmailSummaryService summaryService;

    /** Quem escreve: o técnico logado. O e-mail pode faltar no token. */
    public record Sender(String name, String email) {
    }

    /** O que a tela mostra antes de escrever: para quem vai e o que segue anexado. */
    public record Draft(String recipientName, String recipientEmail, String attachmentFileName,
            long attachmentSizeBytes, String farmName, String fieldName) {
    }

    /** Quem recebeu, para a confirmação na tela. */
    public record Delivery(String recipientName, String recipientEmail) {
    }

    private record Resolved(Report report, Farm farm, String fieldName, Producer producer) {
    }

    public Draft draft(Long reportId, String userId) {
        Resolved resolved = resolve(reportId, userId);
        return new Draft(resolved.producer().getName(), resolved.producer().getEmail().trim(),
                resolved.report().getFileName(), readPdf(resolved.report()).length, resolved.farm().getName(),
                resolved.fieldName());
    }

    public RenderedReportEmail preview(Long reportId, String subject, String message, Sender sender,
            String userId) {
        Resolved resolved = resolve(reportId, userId);
        // O tamanho do anexo aparece no corpo; a prévia lê o mesmo PDF que o envio anexaria.
        return emailPort.render(content(resolved, subject, message, sender, readPdf(resolved.report()).length,
                userId));
    }

    public Delivery send(Long reportId, String subject, String message, Sender sender, String userId) {
        Resolved resolved = resolve(reportId, userId);
        byte[] pdf = readPdf(resolved.report());
        ReportEmailContent content = content(resolved, subject, message, sender, pdf.length, userId);
        emailPort.send(content, pdf);
        // PII (e-mail do produtor) fica fora do log: só o id do relatório.
        log.info("Relatório {} enviado por e-mail ao produtor", reportId);
        return new Delivery(content.recipientName(), content.recipientEmail());
    }

    private Resolved resolve(Long reportId, String userId) {
        Report report = reportFindPort.findByIdAndOwner(reportId, userId)
                .orElseThrow(() -> new ReportNotFoundException(reportId));
        if (!report.isReady()) {
            throw new ReportNotAvailableException(report.getId(), report.getStatus());
        }
        Farm farm = farmFacade.findFarmById(report.getFarmId(), userId);
        String fieldName = report.getFieldId() == null ? "—"
                : fieldFacade.findFieldById(report.getFieldId(), userId).getIdentification();
        Producer producer = producerFacade.findProducerById(farm.getProducerId(), userId);
        if (producer.getEmail() == null || producer.getEmail().isBlank()) {
            throw new ProducerEmailMissingException(producer.getId());
        }
        return new Resolved(report, farm, fieldName, producer);
    }

    private ReportEmailContent content(Resolved resolved, String subject, String message, Sender sender,
            long pdfSizeBytes, String userId) {
        Report report = resolved.report();
        LocalDate date = report.getCreatedAt() == null ? LocalDate.now() : report.getCreatedAt().toLocalDate();
        return new ReportEmailContent(resolved.producer().getName(), resolved.producer().getEmail().trim(),
                subject, message, sender.name(), sender.email(), typeLabel(report.getType()), resolved.fieldName(),
                resolved.farm().getName(), date, report.getFileName(), pdfSizeBytes,
                summaryService.highlights(report, userId));
    }

    private byte[] readPdf(Report report) {
        try (InputStream in = storageReadPort.getObject(report.getObjectKey())) {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Falha ao ler o PDF do relatório " + report.getId(), e);
        }
    }

    private static String typeLabel(ReportType type) {
        return switch (type) {
            case VISIT -> "Relatório de Visita Técnica";
            case MANAGEMENT -> "Relatório de Manejo";
            case FULL_SEASON -> "Relatório de Safra Completa";
        };
    }
}
