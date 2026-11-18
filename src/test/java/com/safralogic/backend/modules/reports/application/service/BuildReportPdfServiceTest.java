package com.safralogic.backend.modules.reports.application.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.infrastructure.agent.worker.reports.ReportWorker;
import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;

/** A IA é paga: pedido que sabidamente não consegue virar PDF não pode chegar a ela. */
class BuildReportPdfServiceTest {

    private final ReportDataLoader dataLoader = mock(ReportDataLoader.class);
    private final ReportPdfBuilder pdfBuilder = mock(ReportPdfBuilder.class);
    private final ReportWorker reportWorker = mock(ReportWorker.class);
    private final BuildReportPdfService service = new BuildReportPdfService(dataLoader, pdfBuilder, reportWorker);

    @Test
    void aiWithoutCycle_isRefusedBeforeTheAiIsCalled() {
        GenerateReportDomainRequest request = GenerateReportDomainRequest.builder().farmId(1L).fieldIds(List.of(10L)).cycleId(null)
                .type(ReportType.VISIT).useAi(true).build();

        assertThatThrownBy(() -> service.build(request, "user-1")).isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(reportWorker);
    }
}
