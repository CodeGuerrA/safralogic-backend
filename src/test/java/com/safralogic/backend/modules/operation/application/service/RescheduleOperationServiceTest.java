package com.safralogic.backend.modules.operation.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.operation.application.exception.OperationNotFoundException;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.port.OperationFindPort;
import com.safralogic.backend.modules.operation.domain.port.OperationUpdatePort;

@ExtendWith(MockitoExtension.class)
class RescheduleOperationServiceTest {

    @Mock
    private OperationFindPort findPort;
    @Mock
    private OperationUpdatePort updatePort;

    private RescheduleOperationService service;

    @BeforeEach
    void setUp() {
        service = new RescheduleOperationService(new FindOperationService(findPort), updatePort);
    }

    @Test
    void should_AnswerNotFound404_when_OperationDoesNotExistOrBelongsToAnotherUser() {
        when(findPort.findByIdAndUserIdForUpdate(9L, "user-1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.execute("user-1", 9L, LocalDate.now(), LocalTime.NOON))
                .isInstanceOfSatisfying(OperationNotFoundException.class,
                        e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.NOT_FOUND));
        verify(updatePort, never()).update(any());
    }
}
