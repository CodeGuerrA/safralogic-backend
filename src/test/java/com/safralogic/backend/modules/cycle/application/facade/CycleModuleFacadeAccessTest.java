package com.safralogic.backend.modules.cycle.application.facade;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.application.service.CompleteCycleService;
import com.safralogic.backend.modules.cycle.application.service.CreateCycleService;
import com.safralogic.backend.modules.cycle.application.service.CycleSeasonService;
import com.safralogic.backend.modules.cycle.application.service.CycleAccessGuard;
import com.safralogic.backend.modules.cycle.application.service.ListCyclesService;
import com.safralogic.backend.modules.cycle.application.service.OwnedCycle;
import com.safralogic.backend.modules.cycle.domain.dto.CompleteCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.dto.CreateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.dto.RecordHarvestDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.field.domain.entity.Field;

import java.math.BigDecimal;

/**
 * SEC-02: cada entrada do módulo de ciclos confere a posse antes de agir. Outro
 * usuário recebe a recusa do guarda e nenhum serviço é chamado.
 */
@ExtendWith(MockitoExtension.class)
class CycleModuleFacadeAccessTest {

    @Mock private CycleAccessGuard guard;
    @Mock private CreateCycleService createCycleService;
    @Mock private CompleteCycleService completeCycleService;
    @Mock private ListCyclesService listCyclesService;
    @Mock private CycleSeasonService cycleSeasonService;

    @InjectMocks private CycleModuleFacadeImpl facade;

    private static FarmNotFoundException notTheOwner() {
        return new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada", 3L);
    }

    @Test
    void create_inAnotherUsersField_createsNothing() {
        doThrow(notTheOwner()).when(guard).requireOwnedField(7L, "outro");

        assertThatThrownBy(() -> facade.createCycle(new CreateCycleDomainRequest(7L), "outro"))
                .isInstanceOf(FarmNotFoundException.class);
        verifyNoInteractions(createCycleService);
    }

    @Test
    void complete_anotherUsersCycle_completesNothing() {
        when(guard.requireOwned(5L, "outro")).thenThrow(notTheOwner());

        assertThatThrownBy(() -> facade.completeCycle(new CompleteCycleDomainRequest(5L), "outro"))
                .isInstanceOf(FarmNotFoundException.class);
        verifyNoInteractions(completeCycleService);
    }

    @Test
    void complete_byTheOwner_checksBeforeCompleting() {
        CompleteCycleDomainRequest request = new CompleteCycleDomainRequest(5L);
        when(guard.requireOwned(5L, "dono")).thenReturn(Cycle.builder().id(5L).fieldId(7L).build());

        facade.completeCycle(request, "dono");

        InOrder order = inOrder(guard, completeCycleService);
        order.verify(guard).requireOwned(5L, "dono");
        order.verify(completeCycleService).execute(request);
    }

    @Test
    void list_andFind_ofAnotherUser_readNothing() {
        doThrow(notTheOwner()).when(guard).requireOwnedField(7L, "outro");
        when(guard.requireOwned(5L, "outro")).thenThrow(notTheOwner());

        assertThatThrownBy(() -> facade.listCyclesByField(7L, "outro")).isInstanceOf(FarmNotFoundException.class);
        assertThatThrownBy(() -> facade.findById(5L, "outro")).isInstanceOf(FarmNotFoundException.class);
        verifyNoInteractions(listCyclesService);
    }

    @Test
    void recordHarvest_inAnotherUsersCycle_recordsNothing() {
        when(guard.requireOwnedWithField(5L, "outro")).thenThrow(notTheOwner());

        assertThatThrownBy(() -> facade.recordHarvest(
                new RecordHarvestDomainRequest(5L, BigDecimal.TEN, null, null), "outro"))
                .isInstanceOf(FarmNotFoundException.class);
        verifyNoInteractions(cycleSeasonService);
    }

    @Test
    void recordHarvest_byTheOwner_checksBeforeRecording() {
        RecordHarvestDomainRequest request = new RecordHarvestDomainRequest(5L, BigDecimal.TEN, null, null);
        OwnedCycle owned = new OwnedCycle(Cycle.builder().id(5L).fieldId(7L).build(), Field.builder().id(7L).build());
        when(guard.requireOwnedWithField(5L, "dono")).thenReturn(owned);

        facade.recordHarvest(request, "dono");

        InOrder order = inOrder(guard, cycleSeasonService);
        order.verify(guard).requireOwnedWithField(5L, "dono");
        order.verify(cycleSeasonService).recordHarvest(owned, request);
    }

    @Test
    void results_ofAnotherUser_readNothing() {
        when(guard.requireOwnedWithField(5L, "outro")).thenThrow(notTheOwner());
        when(guard.requireOwnedField(7L, "outro")).thenThrow(notTheOwner());

        assertThatThrownBy(() -> facade.findResult(5L, "outro")).isInstanceOf(FarmNotFoundException.class);
        assertThatThrownBy(() -> facade.listResultsByField(7L, "outro")).isInstanceOf(FarmNotFoundException.class);
        verifyNoInteractions(cycleSeasonService);
    }

    @Test
    void recordHarvest_inACompletedCycle_isRefusedBeforeRecording() {
        OwnedCycle owned = new OwnedCycle(Cycle.builder().id(5L).fieldId(7L).build(), Field.builder().id(7L).build());
        when(guard.requireOwnedWithField(5L, "dono")).thenReturn(owned);
        when(guard.requireWritable(owned.cycle())).thenThrow(
                new CycleBusinessException(CycleErrorCode.CYCLE_READ_ONLY, "Safra encerrada"));

        assertThatThrownBy(() -> facade.recordHarvest(
                new RecordHarvestDomainRequest(5L, BigDecimal.TEN, null, null), "dono"))
                .isInstanceOfSatisfying(CycleBusinessException.class,
                        e -> org.assertj.core.api.Assertions.assertThat(e.getCycleErrorCode())
                                .isEqualTo(CycleErrorCode.CYCLE_READ_ONLY));
        verifyNoInteractions(cycleSeasonService);
    }

    @Test
    void requireWritable_delegatesToTheGuard_withTheUser() {
        Cycle active = Cycle.builder().id(5L).build();
        when(guard.requireOwnedWritable(5L, "dono")).thenReturn(active);

        facade.requireWritable(5L, "dono");

        verify(guard).requireOwnedWritable(5L, "dono");
    }

    @Test
    void startSeason_inAnotherUsersField_createsNothing() {
        doThrow(notTheOwner()).when(guard).requireOwnedField(7L, "outro");

        assertThatThrownBy(() -> facade.startSeason(7L, "outro", null)).isInstanceOf(FarmNotFoundException.class);
        verifyNoInteractions(createCycleService);
    }

    @Test
    void recordHarvest_andRestoreHarvest_ofAnotherUsersCycle_writeNothing() {
        when(guard.requireOwnedWithField(5L, "outro")).thenThrow(notTheOwner());
        when(guard.requireOwnedWritable(5L, "outro")).thenThrow(notTheOwner());

        assertThatThrownBy(() -> facade.recordHarvest(5L, BigDecimal.TEN, null, null, "outro"))
                .isInstanceOf(FarmNotFoundException.class);
        assertThatThrownBy(() -> facade.restoreHarvest(5L, null, null, null, "outro"))
                .isInstanceOf(FarmNotFoundException.class);
        verifyNoInteractions(cycleSeasonService);
    }
}
