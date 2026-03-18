package com.safralogic.backend.modules.cycle.application.service;

import static org.assertj.core.api.Assertions.assertThat;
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
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;

@ExtendWith(MockitoExtension.class)
class FindCycleServiceTest {

    @Mock private CycleFindPort findPort;
    @InjectMocks private FindCycleService service;

    @Test
    void should_returnCycle_when_found() {
        Cycle cycle = Cycle.builder().id(1L).build();
        when(findPort.findById(1L)).thenReturn(Optional.of(cycle));

        Cycle result = service.execute(1L);

        assertThat(result.getId()).isEqualTo(1L);
    }

    @Test
    void should_throw_when_notFound() {
        when(findPort.findById(99L)).thenReturn(Optional.empty());
        assertThrows(CycleNotFoundException.class, () -> service.execute(99L));
    }
}
