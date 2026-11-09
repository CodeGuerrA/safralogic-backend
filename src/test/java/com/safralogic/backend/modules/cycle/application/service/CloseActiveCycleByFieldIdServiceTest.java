package com.safralogic.backend.modules.cycle.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleSavePort;
import com.safralogic.backend.shared.util.BrazilDateTime;

@ExtendWith(MockitoExtension.class)
class CloseActiveCycleByFieldIdServiceTest {

    @Mock private CycleFindPort findPort;
    @Mock private CycleSavePort savePort;
    @InjectMocks private CloseActiveCycleByFieldIdService service;

    @Test
    void should_completeActiveCycle_when_fieldHasOne() {
        Cycle active = Cycle.builder().id(3L).fieldId(7L).status(CycleStatus.ACTIVE).build();
        when(findPort.findActiveByFieldId(7L)).thenReturn(Optional.of(active));

        service.execute(7L);

        ArgumentCaptor<Cycle> saved = ArgumentCaptor.forClass(Cycle.class);
        verify(savePort).save(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(CycleStatus.COMPLETED);
        assertThat(saved.getValue().getEndDate()).isEqualTo(BrazilDateTime.nowDate());
    }

    @Test
    void should_doNothing_when_fieldHasNoActiveCycle() {
        when(findPort.findActiveByFieldId(7L)).thenReturn(Optional.empty());

        service.execute(7L);

        verify(savePort, never()).save(any());
    }
}
