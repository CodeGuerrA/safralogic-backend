package com.safralogic.backend.modules.operation.application.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.operation.application.service.ListOperationSummariesService;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationSummary;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.domain.port.OperationSummaryListPort;

/** A consulta de fora do módulo: o dono vai junto até a porta, e sem ids nada é consultado. */
class OperationQueryFacadeTest {

    private final OperationSummaryListPort port = mock(OperationSummaryListPort.class);
    private final OperationQueryFacade facade = new OperationQueryFacade(new ListOperationSummariesService(port));

    @Test
    void summaries_goToThePortWithTheOwner_deduplicatingTheIds() {
        OperationSummary summary = new OperationSummary(12L, OperationType.FERTILIZING, LocalDate.of(2026, 11, 16), 1L,
                "Talhão 01");
        when(port.listSummariesByIdsAndUserId(List.of(12L), "ana")).thenReturn(List.of(summary));

        assertThat(facade.summariesByIds(List.of(12L, 12L), "ana")).containsExactly(summary);
        verify(port).listSummariesByIdsAndUserId(List.of(12L), "ana");
    }

    @Test
    void withoutIds_nothingIsQueried() {
        assertThat(facade.summariesByIds(List.of(), "ana")).isEmpty();
        verifyNoInteractions(port);
    }
}
