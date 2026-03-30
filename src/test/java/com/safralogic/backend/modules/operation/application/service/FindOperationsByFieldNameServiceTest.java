package com.safralogic.backend.modules.operation.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.port.OperationListPort;

@ExtendWith(MockitoExtension.class)
class FindOperationsByFieldNameServiceTest {

    @Mock
    private OperationListPort listPort;

    @InjectMocks
    private FindOperationsByFieldNameService service;

    @Test
    void should_call_port_with_correct_parameters() {
        // Arrange
        String fieldName = "Talhao 1";
        String userId = "user-123";
        List<Operation> expectedOperations = List.of(
                Operation.builder().id(1L).build(),
                Operation.builder().id(2L).build());

        when(listPort.listByFieldNameAndUserId(fieldName, userId)).thenReturn(expectedOperations);

        // Act
        List<Operation> result = service.execute(fieldName, userId);

        // Assert
        assertThat(result).hasSize(2);
        assertThat(result).isEqualTo(expectedOperations);
        verify(listPort).listByFieldNameAndUserId(fieldName, userId);
    }
}
