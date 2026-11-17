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
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldByIdReader;
import com.safralogic.backend.modules.operation.application.exception.OperationBusinessException;
import com.safralogic.backend.modules.operation.domain.dto.request.CreateOperationDomainRequest;
import com.safralogic.backend.shared.sync.DuplicateClientRequestException;
import com.safralogic.backend.modules.operation.domain.dto.response.CreateOperationResult;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.domain.port.OperationFindPort;
import com.safralogic.backend.modules.operation.domain.port.OperationSavePort;
import com.safralogic.backend.modules.operation.fixture.OperationFixture;

@ExtendWith(MockitoExtension.class)
class CreateOperationServiceTest {

    @Mock
    private OperationSavePort savePort;
    @Mock
    private OperationFindPort findPort;
    @Mock
    private FieldByIdReader fieldFindPort;
    @Mock
    private CycleFindPort cycleFindPort;

    @Mock
    private PlantingProofRecorder proofRecorder;

    private CreateOperationService service;

    @BeforeEach
    void buildService() {
        service = new CreateOperationService(savePort, findPort, fieldFindPort,
                new OperationCycleSelector(cycleFindPort, cycleFindPort), proofRecorder);
    }

    private CreateOperationDomainRequest buildRequest(Long cycleId) {
        return new CreateOperationDomainRequest(
                1L, cycleId, OperationType.PLANTING,
                LocalDate.now(), LocalTime.now(), BigDecimal.TEN,
                null, null, null, null, null, null, null, null, "user-1");
    }

    @Test
    void should_ReturnCreatedOperation_when_ValidRequestAndFieldExists() {
        CreateOperationDomainRequest request = new CreateOperationDomainRequest(
                1L, 10L, OperationType.PLANTING, LocalDate.now(), LocalTime.of(8, 0),
                new BigDecimal("150.0"), "Uniport 3030", "João Silva",
                "Semente Soy", "120 kg/ha", null, null, null, null, "user-test");
        Operation savedOperation = OperationFixture.validPlantingOperation();

        when(fieldFindPort.findById(anyLong()))
                .thenReturn(Optional.of(Field.builder().id(1L).area(new BigDecimal("500.0")).build()));
        when(cycleFindPort.findById(10L)).thenReturn(Optional.of(Cycle.builder().id(10L).fieldId(1L).build()));
        when(savePort.save(any(Operation.class))).thenReturn(savedOperation);

        Operation result = service.execute(request).operation();

        assertThat(result).isNotNull();
        verify(fieldFindPort).findById(request.fieldId());
        verify(cycleFindPort).findById(10L);
        verify(savePort).save(any(Operation.class));
    }

    @Test
    void should_ThrowNoActiveCycleBusinessError422_when_CycleIdIsNull() {
        when(fieldFindPort.findById(anyLong()))
                .thenReturn(Optional.of(Field.builder().id(1L).area(new BigDecimal("500.0")).build()));
        // O Spring Data recusa id nulo com IllegalArgumentException: era o 500 do cliente.
        lenient().when(cycleFindPort.findById(null))
                .thenThrow(new IllegalArgumentException("The given id must not be null"));

        assertThatThrownBy(() -> service.execute(buildRequest(null)))
                .isInstanceOfSatisfying(OperationBusinessException.class, e -> {
                    assertThat(e.getOperationErrorCode()).isEqualTo(OperationErrorCode.OPERATION_NO_ACTIVE_CYCLE);
                    assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
                });
        verify(savePort, never()).save(any());
    }

    @Test
    void should_UseTheActiveCycle_when_CycleIdIsNullAndTheFieldHasOne() {
        when(fieldFindPort.findById(anyLong()))
                .thenReturn(Optional.of(Field.builder().id(1L).area(new BigDecimal("500.0")).build()));
        Cycle activeCycle = Cycle.builder().id(5L).fieldId(1L).build();
        when(cycleFindPort.findActiveByFieldId(1L)).thenReturn(Optional.of(activeCycle));
        when(cycleFindPort.findById(5L)).thenReturn(Optional.of(activeCycle));
        when(savePort.save(any(Operation.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Operation saved = service.execute(buildRequest(null)).operation();

        assertThat(saved.getCycleId()).isEqualTo(5L);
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
        when(fieldFindPort.findById(1L))
                .thenReturn(Optional.of(Field.builder().id(1L).area(new BigDecimal("500.0")).build()));
        when(cycleFindPort.findById(99L)).thenReturn(Optional.of(Cycle.builder().id(99L).fieldId(1L).build()));
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Operation result = service.execute(buildRequest(99L)).operation();

        assertThat(result.getCycleId()).isEqualTo(99L);
    }

    @Test
    void should_RefuseTheCycle_when_ItBelongsToAnotherField() {
        when(fieldFindPort.findById(1L))
                .thenReturn(Optional.of(Field.builder().id(1L).area(new BigDecimal("500.0")).build()));
        when(cycleFindPort.findById(99L)).thenReturn(Optional.of(Cycle.builder().id(99L).fieldId(2L).build()));

        assertThatThrownBy(() -> service.execute(buildRequest(99L)))
                .isInstanceOf(CycleNotFoundException.class);

        verify(savePort, never()).save(any(Operation.class));
    }

    @Test
    void should_RefuseTheCycle_when_ItIsAlreadyCompleted() {
        when(fieldFindPort.findById(1L))
                .thenReturn(Optional.of(Field.builder().id(1L).area(new BigDecimal("500.0")).build()));
        when(cycleFindPort.findById(99L)).thenReturn(Optional.of(
                Cycle.builder().id(99L).fieldId(1L).status(CycleStatus.COMPLETED).build()));

        assertThatThrownBy(() -> service.execute(buildRequest(99L)))
                .isInstanceOfSatisfying(OperationBusinessException.class, e -> {
                    assertThat(e.getOperationErrorCode()).isEqualTo(OperationErrorCode.OPERATION_CYCLE_COMPLETED);
                    assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
                });

        verify(savePort, never()).save(any(Operation.class));
    }

    // ---- idempotência (app offline): clientRequestId por usuário ----

    private final UUID clientRequestId = UUID.randomUUID();

    private CreateOperationDomainRequest requestWithClientId(Long fieldId) {
        return new CreateOperationDomainRequest(
                fieldId, 10L, OperationType.PLANTING, LocalDate.now(), LocalTime.of(8, 0), BigDecimal.TEN,
                null, null, null, null, null, null, null, null, "user-1", clientRequestId, null);
    }

    private void fieldAndCycleExist() {
        lenient().when(fieldFindPort.findById(1L))
                .thenReturn(Optional.of(Field.builder().id(1L).area(new BigDecimal("500.0")).build()));
        lenient().when(cycleFindPort.findById(10L)).thenReturn(Optional.of(Cycle.builder().id(10L).fieldId(1L).build()));
    }

    @Test
    void should_CreateAndMarkCreated_when_ClientRequestIdIsNew() {
        fieldAndCycleExist();
        when(findPort.findByCreatorAndClientRequestId("user-1", clientRequestId)).thenReturn(Optional.empty());
        when(savePort.save(any(Operation.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateOperationResult result = service.execute(requestWithClientId(1L));

        assertThat(result.created()).isTrue();
        assertThat(result.operation().getClientRequestId()).isEqualTo(clientRequestId);
        assertThat(result.operation().getCreatedBy()).isEqualTo("user-1");
    }

    @Test
    void should_ReturnTheExistingOperationWithoutSaving_when_ClientRequestIdWasAlreadySent() {
        fieldAndCycleExist();
        Operation first = Operation.builder().id(55L).fieldId(1L).clientRequestId(clientRequestId).build();
        when(findPort.findByCreatorAndClientRequestId("user-1", clientRequestId)).thenReturn(Optional.of(first));

        CreateOperationResult result = service.execute(requestWithClientId(1L));

        assertThat(result.created()).isFalse();
        assertThat(result.operation()).isSameAs(first);
        verify(savePort, never()).save(any());
    }

    @Test
    void should_ThrowConflict409_when_ClientRequestIdBelongsToAnotherField() {
        fieldAndCycleExist();
        Operation other = Operation.builder().id(55L).fieldId(2L).clientRequestId(clientRequestId).build();
        when(findPort.findByCreatorAndClientRequestId("user-1", clientRequestId)).thenReturn(Optional.of(other));

        assertThatThrownBy(() -> service.execute(requestWithClientId(1L)))
                .isInstanceOfSatisfying(OperationBusinessException.class, e -> {
                    assertThat(e.getOperationErrorCode())
                            .isEqualTo(OperationErrorCode.OPERATION_CLIENT_REQUEST_ID_CONFLICT);
                    assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
                });
        verify(savePort, never()).save(any());
    }

    @Test
    void should_ReadTheWinnerBack_when_TwoSendsRaceOnTheSameClientRequestId() {
        fieldAndCycleExist();
        Operation winner = Operation.builder().id(55L).fieldId(1L).clientRequestId(clientRequestId).build();
        when(findPort.findByCreatorAndClientRequestId("user-1", clientRequestId))
                .thenReturn(Optional.empty(), Optional.of(winner));
        when(savePort.save(any(Operation.class))).thenThrow(new DuplicateClientRequestException(null));

        CreateOperationResult result = service.execute(requestWithClientId(1L));

        assertThat(result.created()).isFalse();
        assertThat(result.operation()).isSameAs(winner);
    }

    @Test
    void should_NotLookForDuplicates_when_ThereIsNoClientRequestId() {
        fieldAndCycleExist();
        when(savePort.save(any(Operation.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateOperationResult result = service.execute(buildRequest(10L));

        assertThat(result.created()).isTrue();
        verifyNoInteractions(findPort);
    }

    @Test
    void should_RefuseAreaAboveTheFieldArea_when_OperationIs999HaInA120Point5HaField() {
        when(fieldFindPort.findById(1L))
                .thenReturn(Optional.of(Field.builder().id(1L).identification("Gleba A")
                        .area(new BigDecimal("120.5")).build()));
        CreateOperationDomainRequest request = new CreateOperationDomainRequest(
                1L, 10L, OperationType.PLANTING, LocalDate.now(), LocalTime.of(8, 0),
                new BigDecimal("999"), null, null, null, null, null, null, null, null, "user-1");

        assertThatThrownBy(() -> service.execute(request))
                .isInstanceOfSatisfying(OperationBusinessException.class, e -> {
                    assertThat(e.getOperationErrorCode()).isEqualTo(OperationErrorCode.OPERATION_INVALID_AREA);
                    assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                });
        verify(savePort, never()).save(any());
    }
}
