package com.safralogic.backend.modules.operation.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.operation.domain.dto.CreateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.domain.port.OperationSavePort;
import com.safralogic.backend.modules.operation.fixture.OperationFixture;

@ExtendWith(MockitoExtension.class)
class CreateOperationServiceTest {

    @Mock private OperationSavePort savePort;
    @Mock private FieldFindPort fieldFindPort;
    @Mock private CycleFindPort cycleFindPort;

    @InjectMocks
    private CreateOperationService service;

    private CreateOperationDomainRequest buildRequest(Long cycleId) {
        return new CreateOperationDomainRequest(
                1L, cycleId, OperationType.PLANTING,
                LocalDate.now(), LocalTime.now(), BigDecimal.TEN,
                null, null, null, null, null, null, null, null, "user-1");
    }

    @Test
    void should_ReturnCreatedOperation_when_ValidRequestAndFieldExists() {
        CreateOperationDomainRequest request = OperationFixture.validCreatePlantingRequest();
        Operation savedOperation = OperationFixture.validPlantingOperation();

        when(fieldFindPort.findById(anyLong())).thenReturn(Optional.of(Field.builder().id(1L).build()));
        when(cycleFindPort.findActiveByFieldId(anyLong())).thenReturn(Optional.empty());
        when(savePort.save(any(Operation.class))).thenReturn(savedOperation);

        Operation result = service.execute(request);

        assertThat(result).isNotNull();
        verify(fieldFindPort).findById(request.fieldId());
        verify(savePort).save(any(Operation.class));
    }

    @Test
    void should_ThrowFieldNotFoundException_when_FieldDoesNotExist() {
        CreateOperationDomainRequest request = OperationFixture.validCreatePlantingRequest();
        when(fieldFindPort.findById(anyLong())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.execute(request))
                .isInstanceOf(FieldNotFoundException.class);

        verify(savePort, never()).save(any(Operation.class));
    }

    @Test
    void should_use_provided_cycleId_when_not_null() {
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(Field.builder().id(1L).build()));
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Operation result = service.execute(buildRequest(99L));

        assertThat(result.getCycleId()).isEqualTo(99L);
    }

    @Test
    void should_resolve_active_cycle_when_cycleId_is_null() {
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(Field.builder().id(1L).build()));
        when(cycleFindPort.findActiveByFieldId(1L))
                .thenReturn(Optional.of(Cycle.builder().id(55L).build()));
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Operation result = service.execute(buildRequest(null));

        assertThat(result.getCycleId()).isEqualTo(55L);
    }

    @Test
    void should_save_with_null_cycleId_when_no_active_cycle() {
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(Field.builder().id(1L).build()));
        when(cycleFindPort.findActiveByFieldId(1L)).thenReturn(Optional.empty());
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Operation result = service.execute(buildRequest(null));

        assertThat(result.getCycleId()).isNull();
    }
}
