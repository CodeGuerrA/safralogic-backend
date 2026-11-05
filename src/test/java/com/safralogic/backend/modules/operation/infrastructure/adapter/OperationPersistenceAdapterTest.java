package com.safralogic.backend.modules.operation.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import com.safralogic.backend.modules.operation.application.exception.OperationBusinessException;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.fixture.OperationFixture;
import com.safralogic.backend.modules.operation.infrastructure.repository.OperationRepository;
import com.safralogic.backend.modules.operation.infrastructure.repository.entity.OperationJpaEntity;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapper;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;

@ExtendWith(MockitoExtension.class)
class OperationPersistenceAdapterTest {

    @Mock
    private OperationRepository repository;

    @Mock
    private OperationPersistenceMapper mapper;

    @Mock
    private IfMatchPrecondition ifMatch;

    @InjectMocks
    private OperationPersistenceAdapter adapter;

    @Test
    void should_SaveOperation_when_ValidData() {
        // Arrange
        Operation operation = OperationFixture.validPlantingOperation();
        OperationJpaEntity entity = OperationFixture.validJpaEntity();

        when(mapper.toJpaEntity(operation)).thenReturn(entity);
        when(repository.saveAndFlush(entity)).thenReturn(entity);
        when(mapper.toDomain(entity)).thenReturn(operation);

        // Act
        Operation saved = adapter.save(operation);

        // Assert
        assertThat(saved).isNotNull();
        verify(repository).saveAndFlush(entity);
    }

    @Test
    void should_ThrowOperationBusinessException_when_SaveFails() {
        // Arrange
        Operation operation = OperationFixture.validPlantingOperation();
        OperationJpaEntity entity = OperationFixture.validJpaEntity();

        when(mapper.toJpaEntity(operation)).thenReturn(entity);
        when(repository.saveAndFlush(entity)).thenThrow(new DataIntegrityViolationException("DB Error"));

        // Act & Assert
        assertThatThrownBy(() -> adapter.save(operation))
                .isInstanceOf(OperationBusinessException.class)
                .hasMessageContaining("Erro ao salvar operacao");
    }

    @Test
    void should_SaveAllOperations_when_Called() {
        // Arrange
        List<Operation> operations = List.of(OperationFixture.validPlantingOperation());
        OperationJpaEntity entity = OperationFixture.validJpaEntity();
        List<OperationJpaEntity> entities = List.of(entity);

        when(mapper.toJpaEntity(operations.get(0))).thenReturn(entity);
        when(repository.saveAll(entities)).thenReturn(entities);
        when(mapper.toDomain(entity)).thenReturn(operations.get(0));

        // Act
        List<Operation> saved = adapter.saveAll(operations);

        // Assert
        assertThat(saved).hasSize(1);
        verify(repository).saveAll(entities);
    }
}
