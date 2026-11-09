package com.safralogic.backend.modules.reports.infrastructure.listener;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import com.safralogic.backend.modules.reports.application.event.ReportRequestedEvent;
import com.safralogic.backend.modules.reports.application.service.ReportGenerationJob;

import lombok.RequiredArgsConstructor;

/**
 * Leva a montagem do relatório para o pool próprio, fora da requisição.
 *
 * <p>fallbackExecution: o pedido não roda em transação (RequestReportService explica por quê), e sem ela o
 * {@code @TransactionalEventListener} descartaria o evento em silêncio. É seguro: a linha GENERATING já está
 * confirmada no banco quando o evento sai. Com transação, o padrão AFTER_COMMIT garantiria o mesmo.
 */
@Component
@RequiredArgsConstructor
public class ReportGenerationListener {

    private final ReportGenerationJob job;

    @Async("reportTaskExecutor")
    @TransactionalEventListener(fallbackExecution = true)
    public void onReportRequested(ReportRequestedEvent event) {
        job.generate(event);
    }
}
