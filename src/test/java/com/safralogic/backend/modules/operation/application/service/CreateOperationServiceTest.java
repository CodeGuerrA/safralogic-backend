package com.safralogic.backend.modules.operation.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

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
}
