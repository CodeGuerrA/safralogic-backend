package com.safralogic.backend.modules.field.application.listener;

import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.farm.application.event.FarmDeletedEvent;
import com.safralogic.backend.modules.field.application.service.DeactivateFieldsByFarmIdService;

@ExtendWith(MockitoExtension.class)
class FarmDeletedEventListenerTest {

    @Mock
    private DeactivateFieldsByFarmIdService deactivateFieldsByFarmIdService;

    @InjectMocks
    private FarmDeletedEventListener listener;

    @Test
    void should_callDeactivateService_when_farmDeletedEventReceived() {
        FarmDeletedEvent event = new FarmDeletedEvent(10L, "user-test");

        listener.onFarmDeleted(event);

        verify(deactivateFieldsByFarmIdService, times(1)).execute(10L, "user-test");
    }
}
