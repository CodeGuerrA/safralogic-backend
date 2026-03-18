package com.safralogic.backend.modules.cycle.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleListPort;

@ExtendWith(MockitoExtension.class)
class ListCyclesServiceTest {

    @Mock private CycleListPort listPort;
    @InjectMocks private ListCyclesService service;

    @Test
    void should_returnCycles_for_field() {
        List<Cycle> cycles = List.of(
            Cycle.builder().id(1L).fieldId(5L).build(),
            Cycle.builder().id(2L).fieldId(5L).build()
        );
        when(listPort.findAllByFieldId(5L)).thenReturn(cycles);

        List<Cycle> result = service.execute(5L);

        assertThat(result).hasSize(2);
        verify(listPort).findAllByFieldId(5L);
    }

    @Test
    void should_returnEmptyList_when_noCycles() {
        when(listPort.findAllByFieldId(5L)).thenReturn(List.of());
        assertThat(service.execute(5L)).isEmpty();
    }
}
