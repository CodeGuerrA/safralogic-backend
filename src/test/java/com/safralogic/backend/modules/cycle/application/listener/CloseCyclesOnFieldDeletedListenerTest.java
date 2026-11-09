package com.safralogic.backend.modules.cycle.application.listener;

import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.application.service.CloseActiveCycleByFieldIdService;
import com.safralogic.backend.modules.field.application.event.FieldDeletedEvent;

@ExtendWith(MockitoExtension.class)
class CloseCyclesOnFieldDeletedListenerTest {

    @Mock private CloseActiveCycleByFieldIdService closeService;
    @InjectMocks private CloseCyclesOnFieldDeletedListener listener;

    @Test
    void should_closeActiveCycleOfTheField_when_fieldDeleted() {
        listener.onFieldDeleted(new FieldDeletedEvent(7L, "ana"));

        verify(closeService).execute(7L);
    }
}
