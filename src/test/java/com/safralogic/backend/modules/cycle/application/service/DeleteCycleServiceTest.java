package com.safralogic.backend.modules.cycle.application.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleDeletePort;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;

@ExtendWith(MockitoExtension.class)
class DeleteCycleServiceTest {

    @Mock private CycleFindPort findPort;
    @Mock private CycleDeletePort deletePort;
    @InjectMocks private DeleteCycleService service;

    @Test
    void should_deleteCycle_when_exists() {
        when(findPort.findById(1L)).thenReturn(Optional.of(Cycle.builder().id(1L).build()));
        service.execute(1L);
        verify(deletePort).deleteById(1L);
    }

    @Test
    void should_throw_when_notFound() {
        when(findPort.findById(99L)).thenReturn(Optional.empty());
        assertThrows(CycleNotFoundException.class, () -> service.execute(99L));
        verify(deletePort, never()).deleteById(any());
    }
}
