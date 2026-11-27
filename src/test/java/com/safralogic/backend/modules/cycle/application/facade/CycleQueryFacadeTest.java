package com.safralogic.backend.modules.cycle.application.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.cycle.application.service.CycleAccessGuard;
import com.safralogic.backend.modules.cycle.application.service.ListCyclesService;
import com.safralogic.backend.modules.cycle.domain.dto.CycleRef;
import com.safralogic.backend.modules.cycle.domain.dto.CycleSummary;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.ActiveCycleFindPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleIdSearchPort;

class CycleQueryFacadeTest {

    private final ActiveCycleFindPort port = mock(ActiveCycleFindPort.class);
    private final CycleAccessGuard guard = mock(CycleAccessGuard.class);
    private final CycleIdSearchPort idSearchPort = mock(CycleIdSearchPort.class);
    private final ListCyclesService listCycles = mock(ListCyclesService.class);
    private final CycleQueryFacade facade = new CycleQueryFacade(port, guard, idSearchPort, listCycles);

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

    @Test
    void findOwnedCycle_delegatesToTheOwnershipGuard() {
        Cycle cycle = Cycle.builder().id(9L).fieldId(4L).build();
        when(guard.requireOwned(9L, "kc-dono")).thenReturn(cycle);

        assertThat(facade.findOwnedCycle(9L, "kc-dono")).isEqualTo(new CycleRef(9L, 4L));
    }

    @Test
    void findOwnedCycle_cycleOfAnotherUser_failsWithTheGuardsRefusal() {
        when(guard.requireOwned(9L, "kc-outro")).thenThrow(new RuntimeException("not the owner"));

        assertThatThrownBy(() -> facade.findOwnedCycle(9L, "kc-outro")).isInstanceOf(RuntimeException.class);
    }

    @Test
    void requireWritableCycle_checksTheOwnerFirstThenTheSituation() {
        Cycle cycle = Cycle.builder().id(9L).fieldId(4L).build();
        when(guard.requireOwnedWritable(9L, "kc-dono")).thenReturn(cycle);

        assertThat(facade.requireWritableCycle(9L, "kc-dono")).isEqualTo(new CycleRef(9L, 4L));
    }

    @Test
    void findActiveCycleOf_ownedField_returnsTheRefWithoutCheckingTheOwnerAgain() {
        when(port.findActiveByFieldId(1L)).thenReturn(Optional.of(Cycle.builder().id(9L).fieldId(1L).build()));

        assertThat(facade.findActiveCycleOf(1L)).contains(new CycleRef(9L, 1L));
        verifyNoInteractions(guard);
    }

    @Test
    void listCyclesByField_ownedField_listsTheCycles() {
        LocalDate start = LocalDate.of(2025, 9, 1);
        when(listCycles.execute(1L)).thenReturn(List.of(Cycle.builder().id(9L).startDate(start).build()));

        assertThat(facade.listCyclesByField(1L, "kc-dono")).containsExactly(new CycleSummary(9L, start));
    }

    @Test
    void listCyclesByField_fieldOfAnotherUser_failsBeforeListing() {
        when(guard.requireOwnedField(1L, "kc-outro")).thenThrow(new RuntimeException("not the owner"));

        assertThatThrownBy(() -> facade.listCyclesByField(1L, "kc-outro")).isInstanceOf(RuntimeException.class);
        verifyNoInteractions(listCycles);
    }

    @Test
    void findActiveSeason_ownedField_returnsTheViewWithoutTheEntity() {
        when(port.findActiveByFieldId(1L)).thenReturn(Optional.of(Cycle.builder().id(9L).fieldId(1L).name("Soja 2026").build()));

        assertThat(facade.findActiveSeason(1L, "kc-dono")).get().satisfies(view -> {
            assertThat(view.cycleId()).isEqualTo(9L);
            assertThat(view.name()).isEqualTo("Soja 2026");
        });
    }

    @Test
    void findActiveSeason_fieldOfAnotherUser_failsBeforeReadingAnyCycle() {
        when(guard.requireOwnedField(1L, "kc-outro")).thenThrow(new RuntimeException("not the owner"));

        assertThatThrownBy(() -> facade.findActiveSeason(1L, "kc-outro")).isInstanceOf(RuntimeException.class);
        verifyNoInteractions(port);
    }

    @Test
    void findSeason_cycleOfAnotherUser_failsWithTheGuardsRefusal() {
        when(guard.requireOwned(9L, "kc-outro")).thenThrow(new RuntimeException("not the owner"));

        assertThatThrownBy(() -> facade.findSeason(9L, "kc-outro")).isInstanceOf(RuntimeException.class);
    }
}
