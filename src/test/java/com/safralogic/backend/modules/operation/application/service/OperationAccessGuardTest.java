package com.safralogic.backend.modules.operation.application.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.application.facade.CycleModuleFacade;
import com.safralogic.backend.modules.cycle.fixture.ReadOnlyCycleFixture;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;

/** Safra encerrada é só leitura: a regra é a do módulo de safras; aqui só se prova que a operação a consulta. */
@ExtendWith(MockitoExtension.class)
class OperationAccessGuardTest {

    @Mock private FieldModuleFacade fieldModuleFacade;
    @Mock private CycleModuleFacade cycleModuleFacade;

    @InjectMocks private OperationAccessGuard guard;

    @Test
    void writableCycle_asksTheCycleModule_withTheUser() {
        guard.requireWritableCycle(3L, "dono");

        verify(cycleModuleFacade).requireWritable(3L, "dono");
    }

    @Test
    void writableCycle_ofACompletedCycle_passesTheRefusalOn() {
        doThrow(ReadOnlyCycleFixture.refusal()).when(cycleModuleFacade).requireWritable(3L, "dono");

        assertThatThrownBy(() -> guard.requireWritableCycle(3L, "dono"))
                .isInstanceOfSatisfying(CycleBusinessException.class, ReadOnlyCycleFixture::assertIsReadOnlyRefusal);
    }

    /** Operação antiga, sem safra: não há safra para estar encerrada. */
    @Test
    void writableCycle_ofAnOperationWithoutCycle_isNotChecked() {
        guard.requireWritableCycle(null, "dono");

        verifyNoInteractions(cycleModuleFacade);
    }
}
