package com.safralogic.backend.modules.cycle.application.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.application.service.CreateCycleService;
import com.safralogic.backend.modules.cycle.application.service.CycleAccessGuard;
import com.safralogic.backend.modules.cycle.application.service.CycleSeasonService;
import com.safralogic.backend.modules.cycle.application.service.OwnedCycle;
import com.safralogic.backend.modules.cycle.domain.dto.CreateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.dto.RecordHarvestDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.field.domain.entity.Field;

/**
 * SEC-02 na escrita da safra pelo assistente: outro usuário recebe a recusa do guarda e nenhum serviço é chamado; a
 * safra encerrada é só leitura (422), e só a de quem é dono do talhão chega ao serviço.
 */
@ExtendWith(MockitoExtension.class)
class CycleSeasonFacadeAccessTest {

    @Mock private CycleAccessGuard guard;
    @Mock private CreateCycleService createCycleService;
    @Mock private CycleSeasonService cycleSeasonService;

    @InjectMocks private CycleSeasonFacade facade;

    private static FarmNotFoundException notTheOwner() {
        return new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada", 3L);
    }

    @Test
    void startSeason_inAnotherUsersField_createsNothing() {
        doThrow(notTheOwner()).when(guard).requireOwnedField(7L, "outro");

        assertThatThrownBy(() -> facade.startSeason(7L, "outro", null)).isInstanceOf(FarmNotFoundException.class);
        verifyNoInteractions(createCycleService);
    }

    @Test
    void startSeason_byTheOwner_checksTheFieldBeforeCreating() {
        LocalDate day = LocalDate.of(2026, 11, 20);
        when(createCycleService.execute(any())).thenReturn(Cycle.builder().id(5L).fieldId(7L).build());

        var season = facade.startSeason(7L, "dono", day);

        InOrder order = inOrder(guard, createCycleService);
        order.verify(guard).requireOwnedField(7L, "dono");
        order.verify(createCycleService).execute(new CreateCycleDomainRequest(7L, "dono", null, day));
        assertThat(season.cycleId()).isEqualTo(5L);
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

    @Test
    void recordHarvest_onACompletedCycle_isRefused_andWritesNothing() {
        OwnedCycle owned = new OwnedCycle(Cycle.builder().id(5L).fieldId(7L).build(), Field.builder().id(7L).build());
        when(guard.requireOwnedWithField(5L, "dono")).thenReturn(owned);
        doThrow(new CycleBusinessException(CycleErrorCode.CYCLE_READ_ONLY, "Safra encerrada: só leitura"))
                .when(guard).requireWritable(owned.cycle());

        assertThatThrownBy(() -> facade.recordHarvest(5L, BigDecimal.TEN, null, null, "dono"))
                .isInstanceOf(CycleBusinessException.class);
        verifyNoInteractions(cycleSeasonService);
    }

    @Test
    void recordHarvest_byTheOwner_passesTheValuesToTheService() {
        Cycle cycle = Cycle.builder().id(5L).fieldId(7L).build();
        OwnedCycle owned = new OwnedCycle(cycle, Field.builder().id(7L).build());
        when(guard.requireOwnedWithField(5L, "dono")).thenReturn(owned);
        when(cycleSeasonService.recordHarvest(any(), any())).thenReturn(cycle);

        facade.recordHarvest(5L, BigDecimal.TEN, null, null, "dono");

        verify(cycleSeasonService).recordHarvest(owned, new RecordHarvestDomainRequest(5L, BigDecimal.TEN, null, null));
    }
}
