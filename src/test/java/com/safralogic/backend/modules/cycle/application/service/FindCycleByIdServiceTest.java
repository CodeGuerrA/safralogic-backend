package com.safralogic.backend.modules.cycle.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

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
class FindCycleByIdServiceTest {

    @Mock private CycleFindPort findPort;

    @InjectMocks
    private FindCycleByIdService service;

    @Test
    void should_return_cycle_when_found() {
        Cycle cycle = Cycle.builder().id(1L).name("Soja 2025/26").build();
        when(findPort.findById(1L)).thenReturn(Optional.of(cycle));

        Cycle result = service.execute(1L);

        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getName()).isEqualTo("Soja 2025/26");
    }

    @Test
    void should_throw_CycleNotFoundException_when_not_found() {
        when(findPort.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.execute(99L))
                .isInstanceOf(CycleNotFoundException.class);
    }
}
