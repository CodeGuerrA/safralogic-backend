package com.safralogic.backend.modules.operation.application.service;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.port.OperationFindPort;
import com.safralogic.backend.modules.operation.domain.port.OperationSavePort;
import com.safralogic.backend.modules.operation.fixture.OperationFixture;

/**
 * Testes unitários para {@link DeactivateOperationsByFieldIdService}.
 *
 * <p>
 * Cobre os cenários:
 * <ul>
 * <li>Happy path: operações encontradas são inativadas em batch</li>
 * <li>Edge case: nenhuma operação encontrada — saveAll não deve ser
 * chamado</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class DeactivateOperationsByFieldIdServiceTest {

    @Mock
    private OperationFindPort findPort;

    @Mock
    private OperationSavePort savePort;

    @Spy
    private Clock clock = Clock.fixed(Instant.parse("2026-11-17T15:00:00Z"),
            ZoneId.of("America/Sao_Paulo"));

    @InjectMocks
    private DeactivateOperationsByFieldIdService service;

    /**
     * Cenário: talhão com operações ativas.
     * Deve inativar todas as operações e persistir em batch via saveAll.
     */
    @Test
    void should_DeactivateAllOperationsInBatch_when_FieldHasActiveOperations() {
        // Arrange
        Long fieldId = 1L;
        Operation op1 = OperationFixture.validPlantingOperation();
        Operation op2 = OperationFixture.validHarvestingOperation();
        when(findPort.findByFieldId(fieldId)).thenReturn(List.of(op1, op2));
        when(savePort.saveAll(anyList())).thenReturn(List.of(op1, op2));

        // Act
        service.execute(fieldId, "user-test");

        // Assert — saveAll deve ser chamado uma única vez com a lista completa (batch)
        verify(findPort).findByFieldId(fieldId);
        verify(savePort).saveAll(anyList());
    }

    /**
     * Cenário: talhão sem operações ativas.
     * Não deve chamar saveAll quando não há operações a inativar.
     */
    @Test
    void should_SkipSaveAll_when_NoOperationsFoundForField() {
        // Arrange
        Long fieldId = 99L;
        when(findPort.findByFieldId(fieldId)).thenReturn(Collections.emptyList());

        // Act
        service.execute(fieldId, "user-test");

        // Assert — nenhum save deve ser realizado
        verify(savePort, never()).saveAll(anyList());
        verify(savePort, never()).save(org.mockito.ArgumentMatchers.any());
    }

    /**
     * Cenário: verifica que o soft delete é aplicado em todas as operações antes do
     * save.
     * Garante que a flag active=false é setada via deactivate() antes do saveAll.
     */
    @Test
    void should_MarkAllOperationsAsInactive_when_DeactivatingByFieldId() {
        // Arrange
        Long fieldId = 1L;
        Operation op = OperationFixture.validPlantingOperation();
        when(findPort.findByFieldId(fieldId)).thenReturn(List.of(op));
        when(savePort.saveAll(anyList())).thenReturn(List.of(op));

        // Act
        service.execute(fieldId, "user-test");

        // Assert — a operação deve estar marcada como inativa após o deactivate()
        org.assertj.core.api.Assertions.assertThat(op.isActive()).isFalse();
        org.assertj.core.api.Assertions.assertThat(op.getDeactivatedAt()).isNotNull();
    }
}
