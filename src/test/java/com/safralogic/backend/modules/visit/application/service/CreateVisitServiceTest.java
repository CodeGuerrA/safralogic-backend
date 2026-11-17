package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.fixture.ReadOnlyCycleFixture;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldByIdReader;
import com.safralogic.backend.shared.sync.DuplicateClientRequestException;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitResult;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.domain.port.VisitByClientRequestReader;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

@ExtendWith(MockitoExtension.class)
class CreateVisitServiceTest {

    @Mock
    private VisitSavePort savePort;
    @Mock
    private VisitByClientRequestReader clientRequestReader;
    @Mock
    private FieldByIdReader fieldFindPort;
    @Mock
    private CycleFindPort cycleFindPort;
    @Mock
    private FindAgriLibraryPort agriLibraryPort;
    @Mock
    private VisitAccessGuard guard;

    private CreateVisitService service;

    @BeforeEach
    void setUp() {
        service = new CreateVisitService(savePort, clientRequestReader, fieldFindPort, cycleFindPort, cycleFindPort,
                new VisitDiagnosticItemsResolver(agriLibraryPort), guard);
    }

    private final String userId = "user-uuid-123";

    @Test
    void should_createVisit_with_OPEN_status_and_startTime_when_fieldAndCycleExist() throws Exception {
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
        assertThat(result.getStartTime()).isNotNull();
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
        Visit existing = Visit.builder().id(77L).fieldId(1L).userId(userId).clientRequestId(clientRequestId).build();
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(Field.builder().id(1L).build()));
        when(clientRequestReader.findByUserIdAndClientRequestId(userId, clientRequestId))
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
        when(clientRequestReader.findByUserIdAndClientRequestId(userId, clientRequestId)).thenReturn(Optional.empty());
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

        verifyNoInteractions(clientRequestReader);
    }

    @Test
    void should_rereadTheExistingVisit_when_aSimultaneousRequestWinsTheRace() {
        Visit winner = Visit.builder().id(78L).fieldId(1L).userId(userId).clientRequestId(clientRequestId).build();
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(Field.builder().id(1L).build()));
        when(clientRequestReader.findByUserIdAndClientRequestId(userId, clientRequestId))
                .thenReturn(Optional.empty(), Optional.of(winner));
        when(cycleFindPort.findActiveByFieldId(1L)).thenReturn(Optional.of(Cycle.builder().id(10L).build()));
        when(savePort.save(any(Visit.class))).thenThrow(new DuplicateClientRequestException(null));

        CreateVisitResult result = service.execute(requestWithClientId(1L));

        assertThat(result.created()).isFalse();
        assertThat(result.visit()).isSameAs(winner);
    }

    @Test
    void should_answerConflict_when_theClientRequestIdBelongsToADeactivatedVisit() {
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(Field.builder().id(1L).build()));
        when(clientRequestReader.findByUserIdAndClientRequestId(userId, clientRequestId)).thenReturn(Optional.empty());
        when(cycleFindPort.findActiveByFieldId(1L)).thenReturn(Optional.of(Cycle.builder().id(10L).build()));
        when(savePort.save(any(Visit.class))).thenThrow(new DuplicateClientRequestException(null));

        assertThatThrownBy(() -> service.execute(requestWithClientId(1L)))
                .isInstanceOfSatisfying(VisitBusinessException.class, e -> {
                    assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(e.getVisitErrorCode()).isEqualTo(VisitErrorCode.VISIT_CLIENT_REQUEST_ID_CONFLICT);
                });
    }

    @Test
    void should_answerConflict_when_theClientRequestIdWasUsedForAnotherField() {
        Visit other = Visit.builder().id(79L).fieldId(2L).userId(userId).clientRequestId(clientRequestId).build();
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(Field.builder().id(1L).build()));
        when(clientRequestReader.findByUserIdAndClientRequestId(userId, clientRequestId)).thenReturn(Optional.of(other));

        assertThatThrownBy(() -> service.execute(requestWithClientId(1L)))
                .isInstanceOfSatisfying(VisitBusinessException.class,
                        e -> assertThat(e.getVisitErrorCode()).isEqualTo(VisitErrorCode.VISIT_CLIENT_REQUEST_ID_CONFLICT));
        verify(savePort, never()).save(any());
    }

    // ---- campos do app offline: cycleId, startedAt e itens por id (Onda 1c) ----

    private Field field() {
        return Field.builder().id(1L).build();
    }

    private CreateVisitDomainRequest request(LocalDate date, UUID key, Long cycleId, java.time.Instant startedAt,
            java.util.List<com.safralogic.backend.modules.visit.domain.dto.DiagnosticItemDomainRequest> items) {
        return new CreateVisitDomainRequest(1L, userId, "V", date, null, null, null, items, key, cycleId, startedAt);
    }

    @Test
    void should_useTheSentCycle_when_itBelongsToTheFieldAndTheDateFits() {
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field()));
        when(cycleFindPort.findById(5L)).thenReturn(Optional.of(Cycle.builder().id(5L).fieldId(1L)
                .startDate(LocalDate.of(2026, 1, 1)).endDate(LocalDate.of(2026, 6, 30)).build()));
        when(savePort.save(any(Visit.class))).thenAnswer(inv -> inv.getArgument(0));

        Visit visit = service.execute(request(LocalDate.of(2026, 3, 3), null, 5L, null, null)).visit();

        assertThat(visit.getCycleId()).isEqualTo(5L);
        verify(cycleFindPort, never()).findActiveByFieldId(any());
    }

    @Test
    void should_answer422ReadOnly_when_theSentCycleIsCompleted() {
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field()));
        when(cycleFindPort.findById(5L)).thenReturn(Optional.of(Cycle.builder().id(5L).fieldId(1L)
                .startDate(LocalDate.of(2026, 1, 1)).endDate(LocalDate.of(2026, 6, 30))
                .status(com.safralogic.backend.modules.cycle.domain.enums.CycleStatus.COMPLETED).build()));
        doThrow(ReadOnlyCycleFixture.refusal()).when(guard).requireWritableCycle(5L, userId);

        assertThatThrownBy(() -> service.execute(request(LocalDate.of(2026, 3, 3), null, 5L, null, null)))
                .isInstanceOfSatisfying(CycleBusinessException.class, ReadOnlyCycleFixture::assertIsReadOnlyRefusal);
        verify(savePort, never()).save(any());
    }

    @Test
    void should_answerNotFound_when_theSentCycleBelongsToAnotherField() {
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field()));
        when(cycleFindPort.findById(5L)).thenReturn(Optional.of(Cycle.builder().id(5L).fieldId(99L)
                .startDate(LocalDate.of(2026, 1, 1)).build()));

        assertThatThrownBy(() -> service.execute(request(LocalDate.of(2026, 3, 3), null, 5L, null, null)))
                .isInstanceOf(com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException.class);
        verify(savePort, never()).save(any());
    }

    @Test
    void should_answer422_when_theDateIsOutsideTheSentCyclePeriod() {
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field()));
        when(cycleFindPort.findById(5L)).thenReturn(Optional.of(Cycle.builder().id(5L).fieldId(1L)
                .startDate(LocalDate.of(2026, 1, 1)).endDate(LocalDate.of(2026, 6, 30)).build()));

        assertThatThrownBy(() -> service.execute(request(LocalDate.of(2026, 7, 1), null, 5L, null, null)))
                .isInstanceOfSatisfying(VisitBusinessException.class, e -> {
                    assertThat(e.getVisitErrorCode()).isEqualTo(VisitErrorCode.VISIT_DATE_OUTSIDE_CYCLE);
                    assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
                });
    }

    @Test
    void should_takeTheStartTimeFromTheDevice_andKeepTheInstant() {
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field()));
        when(cycleFindPort.findActiveByFieldId(1L)).thenReturn(Optional.of(Cycle.builder().id(10L).build()));
        when(savePort.save(any(Visit.class))).thenAnswer(inv -> inv.getArgument(0));
        java.time.Instant started = java.time.Instant.parse("2026-11-03T11:15:00Z"); // 08:15 em Brasília

        Visit visit = service.execute(request(LocalDate.of(2026, 11, 3), null, null, started, null)).visit();

        assertThat(visit.getStartTime()).isEqualTo(java.time.LocalTime.of(8, 15));
        assertThat(visit.getOccurredAtClient()).isEqualTo(started);
    }

    @Test
    void should_refuseAStartMoreThan24hInTheFuture() {
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field()));

        assertThatThrownBy(() -> service.execute(request(LocalDate.now(), null, null,
                java.time.Instant.now().plus(java.time.Duration.ofHours(25)), null)))
                .isInstanceOf(com.safralogic.backend.shared.sync.ClientDateInFutureException.class);
        verify(savePort, never()).save(any());
    }

    @Test
    void should_answer422ForAMissingDiagnosticItem_onlyWhenTheClientRequestIdWasSent() {
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field()));
        when(clientRequestReader.findByUserIdAndClientRequestId(userId, clientRequestId)).thenReturn(Optional.empty());
        when(cycleFindPort.findActiveByFieldId(1L)).thenReturn(Optional.of(Cycle.builder().id(10L).build()));
        when(agriLibraryPort.findByNameAndUserId("Ferrugem", userId)).thenReturn(Optional.empty());
        var items = java.util.List.of(new com.safralogic.backend.modules.visit.domain.dto.DiagnosticItemDomainRequest(
                "Ferrugem", com.safralogic.backend.modules.visit.domain.enums.SeverityLevel.values()[0], null));

        assertThatThrownBy(() -> service.execute(request(LocalDate.now(), clientRequestId, null, null, items)))
                .isInstanceOfSatisfying(VisitBusinessException.class, e -> {
                    assertThat(e.getVisitErrorCode()).isEqualTo(VisitErrorCode.VISIT_DIAGNOSTIC_ITEM_UNRESOLVED);
                    assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
                });
        verify(savePort, never()).save(any());
    }

    @Test
    void should_dropAMissingDiagnosticItemSilently_whenThereIsNoClientRequestId_likeTheWeb() {
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field()));
        when(cycleFindPort.findActiveByFieldId(1L)).thenReturn(Optional.of(Cycle.builder().id(10L).build()));
        when(agriLibraryPort.findByNameAndUserId("Ferrugem", userId)).thenReturn(Optional.empty());
        when(savePort.save(any(Visit.class))).thenAnswer(inv -> inv.getArgument(0));
        var items = java.util.List.of(new com.safralogic.backend.modules.visit.domain.dto.DiagnosticItemDomainRequest(
                "Ferrugem", com.safralogic.backend.modules.visit.domain.enums.SeverityLevel.values()[0], null));

        Visit visit = service.execute(request(LocalDate.now(), null, null, null, items)).visit();

        assertThat(visit.getDiagnosticItems()).isEmpty();
    }

    @Test
    void should_resolveTheItemByIdInTheUsersOwnLibrary_andNeverByAnotherUsersId() {
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field()));
        when(clientRequestReader.findByUserIdAndClientRequestId(userId, clientRequestId)).thenReturn(Optional.empty());
        when(cycleFindPort.findActiveByFieldId(1L)).thenReturn(Optional.of(Cycle.builder().id(10L).build()));
        var library = new com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary();
        library.setId(12L);
        library.setName("Renomeada em outro aparelho");
        library.setType(com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType.PEST);
        when(agriLibraryPort.findByIdAndUserId(12L, userId)).thenReturn(Optional.of(library));
        when(agriLibraryPort.findByIdAndUserId(13L, userId)).thenReturn(Optional.empty()); // item de outra conta
        when(savePort.save(any(Visit.class))).thenAnswer(inv -> inv.getArgument(0));
        var level = com.safralogic.backend.modules.visit.domain.enums.SeverityLevel.values()[0];

        Visit visit = service.execute(request(LocalDate.now(), clientRequestId, null, null, java.util.List.of(
                new com.safralogic.backend.modules.visit.domain.dto.DiagnosticItemDomainRequest("nome velho", level, 12L))))
                .visit();
        assertThat(visit.getDiagnosticItems()).hasSize(1);

        assertThatThrownBy(() -> service.execute(request(LocalDate.now(), clientRequestId, null, null, java.util.List.of(
                new com.safralogic.backend.modules.visit.domain.dto.DiagnosticItemDomainRequest(null, level, 13L)))))
                .isInstanceOf(VisitBusinessException.class);
    }
}
