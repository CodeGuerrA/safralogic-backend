package com.safralogic.backend.modules.reports.application.service;

import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantLock;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;
import com.safralogic.backend.modules.reports.application.event.ReportRequestedEvent;
import com.safralogic.backend.modules.reports.application.exception.ReportsInProgressLimitException;
import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.enums.ReportFailureCode;
import com.safralogic.backend.modules.reports.domain.enums.ReportStatus;
import com.safralogic.backend.modules.reports.domain.port.ReportInProgressPort;
import com.safralogic.backend.modules.reports.domain.port.ReportReplayPort;
import com.safralogic.backend.modules.reports.domain.port.ReportSavePort;
import com.safralogic.backend.modules.storage.domain.util.ObjectKeyUtils;
import com.safralogic.backend.modules.storage.domain.util.StorageFolder;
import com.safralogic.backend.shared.sync.ClientRequestResult;
import com.safralogic.backend.shared.sync.IdempotentCreation;
import com.safralogic.backend.shared.util.BrazilDateTime;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Recebe o pedido de relatório e devolve na hora, sem montar o PDF (RNF07): confere o acesso, grava o
 * pedido em GENERATING e publica o evento que a montagem em segundo plano consome.
 *
 * <p>Sem @Transactional, de propósito: o saveAndFlush já confirma a linha, e uma transação aqui deixaria a
 * releitura depois da corrida do clientRequestId numa transação abortada pelo PostgreSQL. Por isso o
 * ouvinte usa fallbackExecution, como o SoilAnalysisUploadedListener.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RequestReportService {

    /** Teto por pessoa na fila compartilhada (4 threads + 50, ReportAsyncConfig). */
    static final int MAX_GENERATING_PER_OWNER = 3;

    /**
     * Contar e gravar sob a mesma trava da pessoa, senão uma rajada em paralelo passa inteira pela contagem.
     * Travas fixas escolhidas pelo usuário: a memória não cresce com o número de usuários, e duas pessoas na
     * mesma trava só esperam alguns milissegundos. Vale numa instância, como os baldes do RateLimitingFilter;
     * com mais de uma, a trava passa para o banco.
     */
    private static final int OWNER_LOCK_STRIPES = 64;
    private final ReentrantLock[] ownerLocks = newOwnerLocks();

    private final ReportAccessChecker accessChecker;
    private final ReportSavePort reportSavePort;
    private final ReportReplayPort reportReplayPort;
    private final ReportInProgressPort reportInProgressPort;
    private final ApplicationEventPublisher eventPublisher;

    public Report request(GenerateReportDomainRequest request, String userId, String userName) {
        // Reenvio do app devolve o pedido que já existe, em qualquer situação, sem conferir de novo nem chamar a
        // IA; a mesma chave em outro talhão é 409. O acesso é conferido só ao criar.
        ClientRequestResult<Report> result = IdempotentCreation.run(request.getClientRequestId(),
                () -> reportReplayPort.findByOwnerAndClientRequestId(userId, request.getClientRequestId()),
                existing -> existing.isFromField(request.getFieldIds().get(0)),
                () -> createWithinTheOwnerLimit(request, userId, userName));
        Report pending = result.value();
        if (!result.created()) {
            return pending;
        }

        try {
            eventPublisher.publishEvent(new ReportRequestedEvent(pending.getId(), request));
        } catch (TaskRejectedException queueFull) {
            // Fila cheia: o pedido não fica preso em "gerando" à espera de um trabalho que nunca virá.
            log.warn("Fila de relatórios cheia; pedido marcado como falho: id={}", pending.getId());
            return reportSavePort.save(pending.markFailed(ReportFailureCode.SYSTEM_BUSY));
        }
        log.info("Relatório pedido: id={}, useAi={}", pending.getId(), pending.isUseAi());
        return pending;
    }

    /** Conferido só ao criar: o reenvio de um pedido já feito não ocupa vaga nova e continua respondendo. */
    private Report createWithinTheOwnerLimit(GenerateReportDomainRequest request, String userId, String userName) {
        ReentrantLock lock = ownerLocks[Math.floorMod(userId.hashCode(), OWNER_LOCK_STRIPES)];
        lock.lock();
        try {
            if (reportInProgressPort.countGeneratingByOwner(userId) >= MAX_GENERATING_PER_OWNER) {
                throw new ReportsInProgressLimitException(MAX_GENERATING_PER_OWNER);
            }
            accessChecker.check(request, userId);
            return reportSavePort.save(pendingReport(request, userId, userName));
        } finally {
            lock.unlock();
        }
    }

    private static ReentrantLock[] newOwnerLocks() {
        ReentrantLock[] locks = new ReentrantLock[OWNER_LOCK_STRIPES];
        for (int i = 0; i < locks.length; i++) {
            locks[i] = new ReentrantLock();
        }
        return locks;
    }

    private Report pendingReport(GenerateReportDomainRequest request, String userId, String userName) {
        String fileName = fileName(request);
        return Report.builder()
                .farmId(request.getFarmId())
                .fieldId(request.getFieldIds().get(0))
                .cycleId(request.getCycleId())
                .type(request.getType())
                .periodStart(request.getPeriodStart())
                .periodEnd(request.getPeriodEnd())
                .observation(request.getObservation())
                .useAi(request.isUseAi())
                .fileName(fileName)
                // Única por pedido, não por dia: ObjectKeyUtils só prefixa a data, e o fileName carrega
                // tipo + data; dois pedidos iguais no mesmo dia bateriam na unique de object_key.
                .objectKey(ObjectKeyUtils.generate(StorageFolder.REPORTS, UUID.randomUUID() + "-" + fileName))
                .generatedBy(userId)
                .generatedByName(userName)
                .clientRequestId(request.getClientRequestId())
                .status(ReportStatus.GENERATING)
                .build();
    }

    private String fileName(GenerateReportDomainRequest request) {
        String stamp = BrazilDateTime.nowDate().format(DateTimeFormatter.BASIC_ISO_DATE);
        return "relatorio-" + request.getType().getWireValue() + "-" + stamp + ".pdf";
    }
}
