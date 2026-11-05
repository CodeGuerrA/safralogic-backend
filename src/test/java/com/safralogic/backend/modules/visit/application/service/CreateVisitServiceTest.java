package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.visit.application.exception.DuplicateClientRequestException;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitResult;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

@ExtendWith(MockitoExtension.class)
class CreateVisitServiceTest {

    @Mock
    private VisitSavePort savePort;
    @Mock
    private VisitFindPort visitFindPort;
    @Mock
    private FieldFindPort fieldFindPort;
    @Mock
    private CycleFindPort cycleFindPort;
    @Mock
    private FindAgriLibraryPort agriLibraryPort;

    @InjectMocks
    private CreateVisitService service;

    private final String userId = "user-uuid-123";

    @Test
    void should_createVisit_with_OPEN_status_and_horaInicio_when_fieldAndCycleExist() throws Exception {
        Field field = Field.builder().id(1L).build();
        Cycle cycle = Cycle.builder().id(10L).build();
        CreateVisitDomainRequest request = new CreateVisitDomainRequest(
                1L, userId, "Monitoramento V4", LocalDate.now(),
                "Diagnóstico geral", "Avaliação feita", "Reavaliar em 7 dias", null);

        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field));
        when(cycleFindPort.findActiveByFieldId(1L)).thenReturn(Optional.of(cycle));
        when(savePort.save(any(Visit.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateVisitResult created = service.execute(request);
        Visit result = created.visit();

        assertThat(created.created()).isTrue();
        assertThat(result.getStatus()).isEqualTo(VisitStatus.OPEN);
        assertThat(result.getCycleId()).isEqualTo(10L);
        assertThat(result.getHoraInicio()).isNotNull();
        assertThat(result.isActive()).isTrue();
        verify(savePort).save(any(Visit.class));
    }

    @Test
    void should_throw_FieldNotFoundException_when_field_not_found() {
        CreateVisitDomainRequest request = new CreateVisitDomainRequest(
                99L, userId, "Visita", LocalDate.now(), null, null, null, null);

        when(fieldFindPort.findById(99L)).thenReturn(Optional.empty());

        assertThrows(FieldNotFoundException.class, () -> service.execute(request));
        verify(savePort, never()).save(any());
    }

    @Test
    void should_throw_VisitBusinessException_VISIT_NO_ACTIVE_CYCLE_when_no_active_cycle() {
        Field field = Field.builder().id(1L).build();
        CreateVisitDomainRequest request = new CreateVisitDomainRequest(
                1L, userId, "Visita", LocalDate.now(), null, null, null, null);

        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field));
        when(cycleFindPort.findActiveByFieldId(1L)).thenReturn(Optional.empty());

        assertThrows(VisitBusinessException.class, () -> service.execute(request));
        verify(savePort, never()).save(any());
    }

    // ---- idempotência por clientRequestId ----

    private final UUID clientRequestId = UUID.fromString("0b9d2c1e-6f64-4a53-8d1b-2a1f3c4d5e6f");

    private CreateVisitDomainRequest requestWithClientId(Long fieldId) {
        return new CreateVisitDomainRequest(fieldId, userId, "Visita", LocalDate.now(),
                null, null, null, null, clientRequestId);
    }

    @Test
    void should_returnExistingVisit_withoutSaving_when_sameUserRepeatsTheClientRequestId() {
        Visit existing = Visit.builder().id(77L).fieldId(1L).usuarioId(userId).clientRequestId(clientRequestId).build();
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(Field.builder().id(1L).build()));
        when(visitFindPort.findByUsuarioIdAndClientRequestId(userId, clientRequestId))
                .thenReturn(Optional.of(existing));

        CreateVisitResult result = service.execute(requestWithClientId(1L));

        assertThat(result.created()).isFalse();
        assertThat(result.visit()).isSameAs(existing);
        verify(savePort, never()).save(any());
        verifyNoInteractions(cycleFindPort);
    }

    @Test
    void should_createAndStoreTheClientRequestId_when_itIsNew() {
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(Field.builder().id(1L).build()));
        when(visitFindPort.findByUsuarioIdAndClientRequestId(userId, clientRequestId)).thenReturn(Optional.empty());
        when(cycleFindPort.findActiveByFieldId(1L)).thenReturn(Optional.of(Cycle.builder().id(10L).build()));
        when(savePort.save(any(Visit.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateVisitResult result = service.execute(requestWithClientId(1L));

        assertThat(result.created()).isTrue();
        assertThat(result.visit().getClientRequestId()).isEqualTo(clientRequestId);
    }

    @Test
    void should_notLookUpByClientRequestId_when_requestHasNone() {
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(Field.builder().id(1L).build()));
        when(cycleFindPort.findActiveByFieldId(1L)).thenReturn(Optional.of(Cycle.builder().id(10L).build()));
        when(savePort.save(any(Visit.class))).thenAnswer(inv -> inv.getArgument(0));

        service.execute(new CreateVisitDomainRequest(1L, userId, "V", LocalDate.now(), null, null, null, null));

        verifyNoInteractions(visitFindPort);
    }

    @Test
    void should_rereadTheExistingVisit_when_aSimultaneousRequestWinsTheRace() {
        Visit winner = Visit.builder().id(78L).fieldId(1L).usuarioId(userId).clientRequestId(clientRequestId).build();
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(Field.builder().id(1L).build()));
        when(visitFindPort.findByUsuarioIdAndClientRequestId(userId, clientRequestId))
                .thenReturn(Optional.empty(), Optional.of(winner));
        when(cycleFindPort.findActiveByFieldId(1L)).thenReturn(Optional.of(Cycle.builder().id(10L).build()));
        when(savePort.save(any(Visit.class))).thenThrow(new DuplicateClientRequestException());

        CreateVisitResult result = service.execute(requestWithClientId(1L));

        assertThat(result.created()).isFalse();
        assertThat(result.visit()).isSameAs(winner);
    }

    @Test
    void should_answerConflict_when_theClientRequestIdBelongsToADeactivatedVisit() {
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(Field.builder().id(1L).build()));
        when(visitFindPort.findByUsuarioIdAndClientRequestId(userId, clientRequestId)).thenReturn(Optional.empty());
        when(cycleFindPort.findActiveByFieldId(1L)).thenReturn(Optional.of(Cycle.builder().id(10L).build()));
        when(savePort.save(any(Visit.class))).thenThrow(new DuplicateClientRequestException());

        assertThatThrownBy(() -> service.execute(requestWithClientId(1L)))
                .isInstanceOfSatisfying(VisitBusinessException.class, e -> {
                    assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(e.getVisitErrorCode()).isEqualTo(VisitErrorCode.VISIT_CLIENT_REQUEST_ID_CONFLICT);
                });
    }

    @Test
    void should_answerConflict_when_theClientRequestIdWasUsedForAnotherField() {
        Visit other = Visit.builder().id(79L).fieldId(2L).usuarioId(userId).clientRequestId(clientRequestId).build();
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(Field.builder().id(1L).build()));
        when(visitFindPort.findByUsuarioIdAndClientRequestId(userId, clientRequestId)).thenReturn(Optional.of(other));

        assertThatThrownBy(() -> service.execute(requestWithClientId(1L)))
                .isInstanceOfSatisfying(VisitBusinessException.class,
                        e -> assertThat(e.getVisitErrorCode()).isEqualTo(VisitErrorCode.VISIT_CLIENT_REQUEST_ID_CONFLICT));
        verify(savePort, never()).save(any());
    }
}
