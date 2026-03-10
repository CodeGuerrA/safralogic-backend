package com.safralogic.backend.modules.operation.application.listener;

import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.field.application.event.FieldDeletedEvent;
import com.safralogic.backend.modules.operation.application.service.DeactivateOperationsByFieldIdService;

@ExtendWith(MockitoExtension.class)
class FieldDeletedEventListenerTest {

    @Mock
    private DeactivateOperationsByFieldIdService deactivateOperationsByFieldIdService;

    @InjectMocks
    private FieldDeletedEventListener listener;

    @Test
    void should_callDeactivateService_when_fieldDeletedEventReceived() {
        FieldDeletedEvent event = new FieldDeletedEvent(20L, "user-test");

        listener.onFieldDeleted(event);

        verify(deactivateOperationsByFieldIdService, times(1)).execute(20L, "user-test");
    }
}
