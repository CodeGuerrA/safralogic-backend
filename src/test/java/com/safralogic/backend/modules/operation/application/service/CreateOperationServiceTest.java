package com.safralogic.backend.modules.operation.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.operation.domain.dto.CreateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.port.OperationSavePort;
import com.safralogic.backend.modules.operation.fixture.OperationFixture;

@ExtendWith(MockitoExtension.class)
class CreateOperationServiceTest {

    @Mock
    private OperationSavePort savePort;

    @Mock
    private FieldFindPort fieldFindPort;

    @InjectMocks
    private CreateOperationService service;

    @Test
    void should_ReturnCreatedOperation_when_ValidRequestAndFieldExists() {
        // Arrange
        CreateOperationDomainRequest request = OperationFixture.validCreatePlantingRequest();
        Operation savedOperation = OperationFixture.validPlantingOperation();

        when(fieldFindPort.findById(anyLong())).thenReturn(Optional.of(Field.builder().id(1L).build()));
        when(savePort.save(any(Operation.class))).thenReturn(savedOperation);

        // Act
        Operation result = service.execute(request);

        // Assert
        assertThat(result).isNotNull();
        verify(fieldFindPort).findById(request.fieldId());
        verify(savePort).save(any(Operation.class));
    }

    /**
     * Cenário: talhão não encontrado ou inativo.
     * Deve lançar {@link FieldNotFoundException} e não chamar o savePort.
     */
    @Test
    void should_ThrowFieldNotFoundException_when_FieldDoesNotExist() {
        // Arrange
        CreateOperationDomainRequest request = OperationFixture.validCreatePlantingRequest();
        when(fieldFindPort.findById(anyLong())).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> service.execute(request))
                .isInstanceOf(FieldNotFoundException.class);

        // Nenhuma operação deve ser persistida se o talhão não existir
        verify(savePort, never()).save(any(Operation.class));
    }
}
