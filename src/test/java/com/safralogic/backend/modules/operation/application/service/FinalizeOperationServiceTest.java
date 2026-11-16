package com.safralogic.backend.modules.operation.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.safralogic.backend.modules.operation.application.event.OperationCompletedEvent;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.port.OperationUpdatePort;

@ExtendWith(MockitoExtension.class)
class FinalizeOperationServiceTest {

    private static final String OWNER = "owner-abc";

    @Mock private FindOperationService findOperationService;
    @Mock private OperationUpdatePort updatePort;
    @Mock private ApplicationEventPublisher events;
    @InjectMocks private FinalizeOperationService service;

    @Test
    void finalizing_savesTheOperation_andAnnouncesItToWhoListens() {
        Operation operation = Operation.builder().id(1L).fieldId(7L).cycleId(5L).date(LocalDate.of(2026, 11, 3))
                .status(OperationStatus.PENDING).build();
        when(findOperationService.executeForUpdate(1L, OWNER)).thenReturn(operation);
        when(updatePort.update(operation)).thenReturn(operation);

        Operation finalized = service.execute(1L, OWNER);

        assertThat(finalized.getStatus()).isEqualTo(OperationStatus.COMPLETED);
        verify(events).publishEvent(new OperationCompletedEvent(1L, 7L, 5L, LocalDate.of(2026, 11, 3), OWNER));
    }
}
