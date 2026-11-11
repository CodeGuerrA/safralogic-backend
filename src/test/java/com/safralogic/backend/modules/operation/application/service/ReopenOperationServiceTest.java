package com.safralogic.backend.modules.operation.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.operation.application.exception.OperationBusinessException;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.port.OperationUpdatePort;

@ExtendWith(MockitoExtension.class)
class ReopenOperationServiceTest {

    private static final String DONO = "dono-abc";

    @Mock
    private FindOperationService findOperationService;

    @Mock
    private OperationUpdatePort updatePort;

    @InjectMocks
    private ReopenOperationService service;

    @Test
    void execute_completedOperation_voltaParaPendenteEGrava() {
        Operation operation = Operation.builder().id(1L).status(OperationStatus.COMPLETED).build();
        when(findOperationService.executeForUpdate(1L, DONO)).thenReturn(operation);
        when(updatePort.update(operation)).thenReturn(operation);

        Operation reaberta = service.execute(1L, DONO);

        assertThat(reaberta.getStatus()).isEqualTo(OperationStatus.PENDING);
        verify(updatePort).update(operation);
    }

    @Test
    void execute_pendingOperation_isRefusedAsBusinessErrorWithoutSaving() {
        Operation operation = Operation.builder().id(1L).status(OperationStatus.PENDING).build();
        when(findOperationService.executeForUpdate(1L, DONO)).thenReturn(operation);

        assertThatThrownBy(() -> service.execute(1L, DONO))
                .isInstanceOfSatisfying(OperationBusinessException.class, e -> {
                    assertThat(e.getOperationErrorCode()).isEqualTo(OperationErrorCode.OPERATION_NOT_COMPLETED);
                    assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(e.getOperationId()).isEqualTo(1L);
                });
        verify(updatePort, never()).update(any());
    }
}
