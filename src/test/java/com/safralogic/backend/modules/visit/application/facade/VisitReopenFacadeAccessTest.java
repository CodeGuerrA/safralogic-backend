package com.safralogic.backend.modules.visit.application.facade;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.fixture.ReadOnlyCycleFixture;
import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.visit.application.service.ReopenVisitService;
import com.safralogic.backend.modules.visit.application.service.VisitAccessGuard;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;

/** SEC-02 no Desfazer da finalização: outra conta recebe "não encontrado" e safra encerrada recusa, sem reabrir nada. */
@ExtendWith(MockitoExtension.class)
class VisitReopenFacadeAccessTest {

    @Mock private VisitAccessGuard guard;
    @Mock private ReopenVisitService reopenVisitService;

    @InjectMocks private VisitReopenFacade facade;

    @Test
    void reopen_ofAnotherAccountsVisit_isNotFound_andReopensNothing() {
        when(guard.requireOwned(1L, "outro")).thenThrow(
                new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada", 3L));

        assertThatThrownBy(() -> facade.reopenVisit(1L, "outro")).isInstanceOf(FarmNotFoundException.class);
        verifyNoInteractions(reopenVisitService);
    }

    @Test
    void reopen_ofAVisitOfACompletedCycle_is422_andReopensNothing() {
        Visit visit = Visit.builder().id(1L).fieldId(7L).cycleId(5L).status(VisitStatus.FINALIZED).build();
        when(guard.requireOwned(1L, "dono")).thenReturn(visit);
        org.mockito.Mockito.doThrow(ReadOnlyCycleFixture.refusal()).when(guard).requireWritableCycle(5L, "dono");

        assertThatThrownBy(() -> facade.reopenVisit(1L, "dono"))
                .isInstanceOfSatisfying(CycleBusinessException.class, ReadOnlyCycleFixture::assertIsReadOnlyRefusal);
        verifyNoInteractions(reopenVisitService);
    }

    @Test
    void reopen_ofTheOwnersVisit_reopensIt() {
        Visit visit = Visit.builder().id(1L).fieldId(7L).cycleId(5L).status(VisitStatus.FINALIZED).build();
        when(guard.requireOwned(1L, "dono")).thenReturn(visit);

        facade.reopenVisit(1L, "dono");

        verify(reopenVisitService).execute(1L);
    }
}
