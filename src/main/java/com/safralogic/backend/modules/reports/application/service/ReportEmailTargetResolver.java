package com.safralogic.backend.modules.reports.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.reports.application.exception.ProducerEmailMissingException;
import com.safralogic.backend.modules.reports.application.exception.ReportEmailAttachmentTooLargeException;
import com.safralogic.backend.modules.reports.application.exception.ReportNotAvailableException;
import com.safralogic.backend.modules.reports.application.exception.ReportNotFoundException;
import com.safralogic.backend.modules.reports.domain.dto.ReportEmailTarget;
import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.port.ReportFindPort;
import com.safralogic.backend.modules.storage.domain.port.StorageMetadataPort;

import lombok.RequiredArgsConstructor;

/**
 * Resolve para quem o e-mail vai, só depois de conferir, pelo usuário logado, o relatório, a fazenda e o
 * produtor (um elo alheio é 404). O destinatário nunca vem do cliente: assim a rota não serve de relé para
 * mandar e-mail a endereço escolhido por quem chama. O tamanho do PDF sai dos metadados do storage, sem baixá-lo.
 */
@Service
@RequiredArgsConstructor
public class ReportEmailTargetResolver {

    /** O que cabe num e-mail com folga (Gmail aceita 25 MB, e o base64 do anexo cresce cerca de um terço). */
    public static final long MAX_ATTACHMENT_BYTES = 15L * 1024 * 1024;

    private final ReportFindPort reportFindPort;
    private final ReportDataLoader dataLoader;
    private final StorageMetadataPort storageMetadataPort;

    public ReportEmailTarget resolve(Long reportId, String userId) {
        Report report = reportFindPort.findByIdAndOwner(reportId, userId)
                .orElseThrow(() -> new ReportNotFoundException(reportId));
        if (!report.isReady()) {
            throw new ReportNotAvailableException(report.getId(), report.getStatus());
        }
        ReportParties parties = dataLoader.loadParties(report, userId);
        if (parties.producerEmail() == null || parties.producerEmail().isBlank()) {
            throw new ProducerEmailMissingException(parties.producerId());
        }
        // Acima do limite, recusa antes de montar ou baixar qualquer coisa, e antes de gastar a cota ou a chave.
        long size = storageMetadataPort.sizeOf(report.getObjectKey());
        if (size > MAX_ATTACHMENT_BYTES) {
            throw new ReportEmailAttachmentTooLargeException(report.getId(), size, MAX_ATTACHMENT_BYTES);
        }
        return new ReportEmailTarget(report, parties.farmName(), parties.fieldName(), parties.producerName(),
                parties.producerEmail().trim(), size);
    }
}
