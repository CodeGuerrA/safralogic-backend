package com.safralogic.backend.modules.reports.application.service;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.retry.support.RetryTemplate;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.reports.application.event.ReportRequestedEvent;
import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.enums.ReportFailureCode;
import com.safralogic.backend.modules.reports.domain.enums.ReportStatus;
import com.safralogic.backend.modules.reports.domain.port.ReportGenerationPort;
import com.safralogic.backend.modules.reports.domain.port.ReportSavePort;

import lombok.extern.slf4j.Slf4j;

/**
 * Monta o PDF de um pedido em GENERATING e o arquiva, fora da requisição.
 *
 * <p>Duas falhas, dois tratamentos:
 * <ul>
 * <li>Montar o PDF não é retentado: com os mesmos dados falharia de novo, e repetir a montagem chamaria a IA
 * (paga) outra vez. Falhou, vira FAILED (GENERATION_ERROR).</li>
 * <li>Arquivar (upload ao storage e gravar "pronto") é I/O que oscila: até 3 tentativas com espera crescente
 * (reportArchiveRetry). Esgotadas, vira FAILED (STORAGE_UNAVAILABLE). O PDF já montado é reaproveitado em
 * cada tentativa.</li>
 * </ul>
 */
@Slf4j
@Service
public class ReportGenerationJob {

    private final BuildReportPdfService buildPdfService;
    private final StoreGeneratedReportService storeService;
    private final ReportGenerationPort generationPort;
    private final ReportSavePort savePort;
    private final RetryTemplate archiveRetry;

    public ReportGenerationJob(BuildReportPdfService buildPdfService, StoreGeneratedReportService storeService,
            ReportGenerationPort generationPort, ReportSavePort savePort,
            @Qualifier("reportArchiveRetry") RetryTemplate archiveRetry) {
        this.buildPdfService = buildPdfService;
        this.storeService = storeService;
        this.generationPort = generationPort;
        this.savePort = savePort;
        this.archiveRetry = archiveRetry;
    }

    public void generate(ReportRequestedEvent event) {
        Report pending = generationPort.findById(event.reportId())
                .filter(report -> report.getStatus() == ReportStatus.GENERATING)
                .orElse(null);
        if (pending == null) {
            log.warn("Pedido de relatório fora de geração; nada a fazer: id={}", event.reportId());
            return;
        }

        try {
            byte[] pdf = buildPdfService.build(event.request(), pending.getGeneratedBy());
            archive(pending, pdf);
        } catch (Throwable failure) {
            // Throwable de propósito: um Error (falta de memória ao embutir fotos) também não pode deixar o
            // pedido em GENERATING, que conta no limite de 3 por pessoa.
            log.error("Falha ao montar o PDF do relatório id={}", pending.getId(), failure);
            recordFailure(pending, ReportFailureCode.GENERATION_ERROR);
        }
    }

    private void archive(Report pending, byte[] pdf) {
        archiveRetry.execute(
                context -> storeService.archive(pending, pdf),
                context -> {
                    log.error("Storage indisponível depois de {} tentativas; relatório id={} marcado como falho",
                            context.getRetryCount(), pending.getId(), context.getLastThrowable());
                    return recordFailure(pending, ReportFailureCode.STORAGE_UNAVAILABLE);
                });
    }

    /**
     * Grava o fim de linha FAILED sem nunca lançar: o banco pode ser justamente o que falhou, e uma exceção
     * aqui sairia pelo executor assíncrono sem trocar a situação. Se a gravação falhar, a linha segue em
     * GENERATING e a varredura agendada (InterruptedReportsRecovery) a marca INTERRUPTED depois do prazo.
     */
    private Report recordFailure(Report pending, ReportFailureCode reason) {
        try {
            return savePort.save(pending.markFailed(reason));
        } catch (Throwable saveFailure) {
            log.error("Não foi possível gravar a falha do relatório id={}; a varredura de interrompidos o resolve",
                    pending.getId(), saveFailure);
            return pending;
        }
    }
}
