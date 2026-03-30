package com.safralogic.backend.modules.operation.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.operation.domain.dto.response.OperationResponse;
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
        List<OperationResponse> expectedOperations = List.of(
                new OperationResponse("Sowing", LocalDate.now(), LocalTime.now(), "Talhão 1", "Fazenda X", "Cuiabá",
                        "MT", "João"),
                new OperationResponse("Harvesting", LocalDate.now(), LocalTime.now(), "Talhão 1", "Fazenda X", "Cuiabá",
                        "MT", "João"));

        when(listPort.listDetailsByFieldNameAndUserId(fieldName, userId)).thenReturn(expectedOperations);

        // Act
        List<OperationResponse> result = service.execute(fieldName, userId);

        // Assert
        assertThat(result).hasSize(2);
        assertThat(result).isEqualTo(expectedOperations);
        verify(listPort).listDetailsByFieldNameAndUserId(fieldName, userId);
    }
}
