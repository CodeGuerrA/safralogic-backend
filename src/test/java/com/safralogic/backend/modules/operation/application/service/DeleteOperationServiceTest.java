package com.safralogic.backend.modules.operation.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.fixture.ReadOnlyCycleFixture;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.port.OperationSavePort;

@ExtendWith(MockitoExtension.class)
class DeleteOperationServiceTest {

    private static final String DONO = "dono-abc";

    @Mock private FindOperationService findOperationService;
    @Mock private OperationSavePort savePort;
    @Mock private OperationAccessGuard guard;
    @Spy private Clock clock = Clock.fixed(Instant.parse("2026-11-17T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));

    @InjectMocks private DeleteOperationService service;

    @Test
    void execute_operationOfAnActiveCycle_isDeactivated() {
        Operation operation = Operation.builder().id(1L).cycleId(3L).build();
        when(findOperationService.execute(1L, DONO)).thenReturn(operation);

        service.execute(1L, DONO);

        assertThat(operation.isActive()).isFalse();
        verify(guard).requireWritableCycle(3L, DONO);
        verify(savePort).save(operation);
    }

    @Test
    void execute_operationOfACompletedCycle_isKept_andRefusedWith422() {
        Operation operation = Operation.builder().id(1L).cycleId(3L).build();
        when(findOperationService.execute(1L, DONO)).thenReturn(operation);
        doThrow(ReadOnlyCycleFixture.refusal()).when(guard).requireWritableCycle(3L, DONO);

        assertThatThrownBy(() -> service.execute(1L, DONO))
                .isInstanceOfSatisfying(CycleBusinessException.class, ReadOnlyCycleFixture::assertIsReadOnlyRefusal);
        assertThat(operation.isActive()).isTrue();
        verify(savePort, never()).save(any());
    }
}
