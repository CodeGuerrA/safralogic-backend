package com.safralogic.backend.modules.cycle.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;

/**
 * SEC-02: o ciclo não guarda dono — é de quem é dono do talhão dele, pela mesma
 * regra do FieldModuleFacade. Outro usuário recebe "não encontrado".
 */
@ExtendWith(MockitoExtension.class)
class CycleAccessGuardTest {

    @Mock private FindCycleByIdService findCycleByIdService;
    @Mock private FieldModuleFacade fieldModuleFacade;

    @InjectMocks private CycleAccessGuard guard;

    @Test
    void cycleOfTheOwnersField_isReturned() {
        Cycle cycle = Cycle.builder().id(5L).fieldId(7L).build();
        when(findCycleByIdService.execute(5L)).thenReturn(cycle);

        assertThat(guard.requireOwned(5L, "dono")).isSameAs(cycle);
        verify(fieldModuleFacade).findFieldById(7L, "dono");
    }

    @Test
    void cycleOfAnotherUsersField_isNotFound() {
        when(findCycleByIdService.execute(5L)).thenReturn(Cycle.builder().id(5L).fieldId(7L).build());
        when(fieldModuleFacade.findFieldById(7L, "outro"))
                .thenThrow(new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada", 3L));

        assertThatThrownBy(() -> guard.requireOwned(5L, "outro")).isInstanceOf(FarmNotFoundException.class);
    }

    @Test
    void unknownCycle_isNotFoundBeforeLookingAtTheField() {
        when(findCycleByIdService.execute(99L)).thenThrow(
                new CycleNotFoundException(CycleErrorCode.CYCLE_NOT_FOUND, "Ciclo não encontrado", 99L));

        assertThatThrownBy(() -> guard.requireOwned(99L, "dono")).isInstanceOf(CycleNotFoundException.class);
        verify(fieldModuleFacade, never()).findFieldById(anyLong(), anyString());
    }
}
