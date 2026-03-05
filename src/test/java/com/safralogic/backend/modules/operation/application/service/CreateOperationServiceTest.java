package com.safralogic.backend.modules.operation.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.domain.dto.CreateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.port.OperationSavePort;
import com.safralogic.backend.modules.operation.fixture.OperationFixture;

@ExtendWith(MockitoExtension.class)
class CreateOperationServiceTest {

    @Mock
    private OperationSavePort savePort;

    @Mock
    private FieldModuleFacade fieldFacade;

    @InjectMocks
    private CreateOperationService service;

    @Test
    void should_ReturnCreatedOperation_when_ValidRequestAndFieldExists() {
        // Arrange
        CreateOperationDomainRequest request = OperationFixture.validCreatePlantingRequest();
        Operation savedOperation = OperationFixture.validPlantingOperation();

        // Simula que o Talhão existe no módulo vizinho
        when(fieldFacade.findFieldById(anyLong())).thenReturn(Field.builder().id(1L).build());

        when(savePort.save(any(Operation.class))).thenReturn(savedOperation);

        // Act
        Operation result = service.execute(request);

        // Assert
        /** Simulação de criar operação com sucesso e delegação ao savePort. */
        assertThat(result).isNotNull();
        verify(fieldFacade).findFieldById(request.fieldId());
        verify(savePort).save(any(Operation.class));
    }
}
