package com.safralogic.backend.modules.operation.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.fixture.OperationFixture;
import com.safralogic.backend.modules.operation.infrastructure.exception.OperationPersistenceException;
import com.safralogic.backend.modules.operation.infrastructure.repository.OperationRepository;
import com.safralogic.backend.modules.operation.infrastructure.repository.entity.OperationJpaEntity;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapper;

@ExtendWith(MockitoExtension.class)
class OperationPersistenceAdapterTest {

    @Mock
    private OperationRepository repository;

    @Mock
    private OperationPersistenceMapper mapper;

    @InjectMocks
    private OperationPersistenceAdapter adapter;

    @Test
    void should_SaveOperation_when_ValidData() {
        // Arrange
        Operation operation = OperationFixture.validPlantingOperation();
        OperationJpaEntity entity = OperationFixture.validJpaEntity();

        when(mapper.toJpaEntity(operation)).thenReturn(entity);
        when(repository.save(entity)).thenReturn(entity);
        when(mapper.toDomain(entity)).thenReturn(operation);

        // Act
        Operation saved = adapter.save(operation);

        // Assert
        assertThat(saved).isNotNull();
        verify(repository).save(entity);
    }

    @Test
    void should_ThrowOperationPersistenceException_when_SaveFails() {
        // Arrange
        Operation operation = OperationFixture.validPlantingOperation();
        OperationJpaEntity entity = OperationFixture.validJpaEntity();

        when(mapper.toJpaEntity(operation)).thenReturn(entity);
        when(repository.save(entity)).thenThrow(new DataIntegrityViolationException("DB Error"));

        // Act & Assert
        assertThatThrownBy(() -> adapter.save(operation))
                .isInstanceOf(OperationPersistenceException.class)
                .hasMessageContaining("Erro ao salvar operacao");
    }

    @Test
    void should_DeleteOperation_when_MethodCalled() {
        // Act
        adapter.deleteById(1L);

        // Assert
        verify(repository).deleteById(1L);
    }

    @Test
    void should_ThrowOperationPersistenceException_when_DeleteFails() {
        // Arrange
        doThrow(new DataIntegrityViolationException("DB Error")).when(repository).deleteById(1L);

        // Act & Assert
        assertThatThrownBy(() -> adapter.deleteById(1L))
                .isInstanceOf(OperationPersistenceException.class)
                .hasMessageContaining("Erro ao deletar operacao");
    }
}
