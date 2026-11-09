package com.safralogic.backend.modules.reports.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.port.ReportSavePort;
import com.safralogic.backend.modules.storage.domain.port.StorageUploadPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Arquiva o PDF montado em segundo plano: grava o arquivo na chave reservada no pedido e marca o
 * relatório como pronto.
 *
 * Falha aqui PROPAGA, de propósito: quem chama (ReportGenerationJob) retenta e, esgotadas as tentativas,
 * marca FAILED. O arquivo arquivado é a única cópia que existe; dizer "pronto" sem ele seria entregar um
 * relatório que não abre. Regravar a mesma chave numa nova tentativa é seguro: o storage sobrescreve.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StoreGeneratedReportService {

    private static final String PDF_CONTENT_TYPE = "application/pdf";

    private final StorageUploadPort storageUploadPort;
    private final ReportSavePort reportSavePort;

    public Report archive(Report pending, byte[] pdfContent) {
        storageUploadPort.upload(pdfContent, PDF_CONTENT_TYPE, pending.getObjectKey());
        Report ready = reportSavePort.save(pending.markReady());
        log.info("Relatório arquivado: id={}, objectKey={}", ready.getId(), ready.getObjectKey());
        return ready;
    }
}
