package com.safralogic.backend.modules.inventory.application;

import static org.mockito.Mockito.verify;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.inventory.application.listener.OperationStatusEventListener;
import com.safralogic.backend.modules.inventory.application.service.ConsumeOperationInputsService;
import com.safralogic.backend.modules.inventory.application.service.ReverseOperationInputsService;
import com.safralogic.backend.modules.operation.application.event.OperationCompletedEvent;
import com.safralogic.backend.modules.operation.application.event.OperationReopenedEvent;

@ExtendWith(MockitoExtension.class)
class OperationStatusEventListenerTest {

    @Mock private ConsumeOperationInputsService consumeService;
    @Mock private ReverseOperationInputsService reverseService;
    @InjectMocks private OperationStatusEventListener listener;

    @Test
    void aCompletedOperation_goesToTheConsumption() {
        OperationCompletedEvent event = new OperationCompletedEvent(1L, 7L, 5L, LocalDate.of(2026, 11, 3), "ana");

        listener.onOperationCompleted(event);

        verify(consumeService).execute(event);
    }

    @Test
    void aReopenedOperation_goesToTheReversal() {
        OperationReopenedEvent event = new OperationReopenedEvent(1L, "ana");

        listener.onOperationReopened(event);

        verify(reverseService).execute(event);
    }
}
