package com.safralogic.backend.modules.cycle.application.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.cycle.application.service.CycleAccessGuard;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.ActiveCycleFindPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleIdSearchPort;

class CycleQueryFacadeTest {

    private final ActiveCycleFindPort port = mock(ActiveCycleFindPort.class);
    private final CycleAccessGuard guard = mock(CycleAccessGuard.class);
    private final CycleIdSearchPort idSearchPort = mock(CycleIdSearchPort.class);
    private final CycleQueryFacade facade = new CycleQueryFacade(port, guard, idSearchPort);

    @Test
    void findActiveCycle_ownedField_returnsTheActiveCycle() {
        Cycle cycle = Cycle.builder().id(9L).build();
        when(port.findActiveByFieldId(1L)).thenReturn(Optional.of(cycle));

        assertThat(facade.findActiveCycle(1L, "kc-dono")).contains(cycle);
    }

    @Test
    void findActiveCycle_fieldOfAnotherUser_failsBeforeReadingAnyCycle() {
        when(guard.requireOwnedField(1L, "kc-outro")).thenThrow(new RuntimeException("not the owner"));

        assertThatThrownBy(() -> facade.findActiveCycle(1L, "kc-outro")).isInstanceOf(RuntimeException.class);
        verifyNoInteractions(port);
    }

    @Test
    void findOwnedIdsByName_term_pedeAPortaComODono() {
        when(idSearchPort.findIdsByOwnerAndName("kc-dono", "safra")).thenReturn(List.of(9L));

        assertThat(facade.findOwnedIdsByName("kc-dono", "safra")).containsExactly(9L);
        assertThat(facade.findOwnedIdsByName("kc-outro", "safra")).isEmpty();
    }
}
