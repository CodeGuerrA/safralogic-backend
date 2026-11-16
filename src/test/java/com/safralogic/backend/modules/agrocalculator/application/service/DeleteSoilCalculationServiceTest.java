package com.safralogic.backend.modules.agrocalculator.application.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mockito;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.agrocalculator.application.exception.SoilCalculationNotFoundException;
import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;
import com.safralogic.backend.modules.agrocalculator.domain.port.SoilCalculationDeletePort;
import com.safralogic.backend.modules.agrocalculator.domain.port.SoilCalculationFindPort;
import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.application.facade.CycleModuleFacade;
import com.safralogic.backend.modules.cycle.fixture.ReadOnlyCycleFixture;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;

/** O histórico de cálculos de uma safra encerrada é só leitura; o dono é conferido antes da safra (404 primeiro). */
@ExtendWith(MockitoExtension.class)
class DeleteSoilCalculationServiceTest {

    @Mock private FieldModuleFacade fieldModuleFacade;
    @Mock private CycleModuleFacade cycleModuleFacade;
    @Mock private SoilCalculationFindPort findPort;
    @Mock private SoilCalculationDeletePort deletePort;

    @InjectMocks private DeleteSoilCalculationService service;

    private static SoilCalculation calculation(Long cycleId) {
        return SoilCalculation.builder().id(9L).fieldId(7L).cycleId(cycleId).build();
    }

    @Test
    void calculationOfAnActiveCycle_isDeleted_afterTheOwnerAndTheCycleAreChecked() {
        when(findPort.findById(9L)).thenReturn(Optional.of(calculation(5L)));

        service.execute(9L, "dono");

        InOrder order = Mockito.inOrder(fieldModuleFacade, cycleModuleFacade, deletePort);
        order.verify(fieldModuleFacade).findFieldById(7L, "dono");
        order.verify(cycleModuleFacade).requireWritable(5L, "dono");
        order.verify(deletePort).delete(9L);
    }

    @Test
    void calculationOfACompletedCycle_isKept_andRefusedWith422() {
        when(findPort.findById(9L)).thenReturn(Optional.of(calculation(5L)));
        doThrow(ReadOnlyCycleFixture.refusal()).when(cycleModuleFacade).requireWritable(5L, "dono");

        assertThatThrownBy(() -> service.execute(9L, "dono"))
                .isInstanceOfSatisfying(CycleBusinessException.class, ReadOnlyCycleFixture::assertIsReadOnlyRefusal);
        verify(deletePort, never()).delete(anyLong());
    }

    @Test
    void calculationWithoutCycle_isDeletedWithoutCheckingACycle() {
        when(findPort.findById(9L)).thenReturn(Optional.of(calculation(null)));

        service.execute(9L, "dono");

        verifyNoInteractions(cycleModuleFacade);
        verify(deletePort).delete(9L);
    }

    @Test
    void calculationOfAnotherUser_isRefusedBeforeLookingAtTheCycle() {
        when(findPort.findById(9L)).thenReturn(Optional.of(calculation(5L)));
        doThrow(new SoilCalculationNotFoundException(9L)).when(fieldModuleFacade).findFieldById(7L, "outro");

        assertThatThrownBy(() -> service.execute(9L, "outro")).isInstanceOf(SoilCalculationNotFoundException.class);
        verifyNoInteractions(cycleModuleFacade);
        verify(deletePort, never()).delete(anyLong());
    }
}
