package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.dto.FinalizeVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.domain.port.VisitLockPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

@ExtendWith(MockitoExtension.class)
class FinalizeVisitServiceTest {

    @Mock private VisitLockPort lockPort;
    @Mock private VisitSavePort savePort;

    @InjectMocks
    private FinalizeVisitService service;

    @Test
    void should_finalize_visit_and_set_endTime() {
        Visit visit = Visit.builder().id(1L).status(VisitStatus.OPEN).build();
        when(lockPort.findByIdForUpdate(1L)).thenReturn(Optional.of(visit));
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Visit result = service.execute(new FinalizeVisitDomainRequest(1L));

        assertThat(result.getStatus()).isEqualTo(VisitStatus.FINALIZED);
        assertThat(result.getEndDate()).isNotNull();
        assertThat(result.getEndTime()).isNotNull();
        verify(savePort).save(visit);
    }

    @Test
    void should_throw_VisitNotFoundException_when_not_found() {
        when(lockPort.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        FinalizeVisitDomainRequest request = new FinalizeVisitDomainRequest(99L);
        assertThrows(VisitNotFoundException.class, () -> service.execute(request));
        verify(savePort, never()).save(any());
    }

    @Test
    void should_returnTheSameVisitWithoutChanging_when_alreadyFinalized() {
        // Reenvio do app offline: a finalização é um estado final absoluto, repetir é inofensivo.
        LocalDate endDate = LocalDate.of(2026, 3, 21);
        LocalTime endTime = LocalTime.of(16, 30);
        Visit visit = Visit.builder().id(1L).status(VisitStatus.FINALIZED).endDate(endDate).endTime(endTime).build();
        when(lockPort.findByIdForUpdate(1L)).thenReturn(Optional.of(visit));

        Visit result = service.execute(new FinalizeVisitDomainRequest(1L));

        assertThat(result).isSameAs(visit);
        assertThat(result.getEndTime()).isEqualTo(endTime);
        assertThat(result.getEndDate()).isEqualTo(endDate);
        verify(savePort, never()).save(any());
    }

    @Test
    void should_useTheDeviceClockForTheEnd_andKeepTheInstant() {
        Visit visit = Visit.builder().id(1L).status(VisitStatus.OPEN).build();
        when(lockPort.findByIdForUpdate(1L)).thenReturn(Optional.of(visit));
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));
        java.time.Instant finished = java.time.Instant.parse("2026-11-03T13:40:00Z"); // 10:40 em Brasília

        Visit result = service.execute(new FinalizeVisitDomainRequest(1L, finished));

        assertThat(result.getEndTime()).isEqualTo(LocalTime.of(10, 40));
        assertThat(result.getEndDate()).isEqualTo(LocalDate.of(2026, 11, 3));
        assertThat(result.getFinishedAtClient()).isEqualTo(finished);
    }

    @Test
    void should_refuseAnEndMoreThan24hInTheFuture_andSaveNothing() {
        Visit visit = Visit.builder().id(1L).status(VisitStatus.OPEN).build();
        when(lockPort.findByIdForUpdate(1L)).thenReturn(Optional.of(visit));
        FinalizeVisitDomainRequest request = new FinalizeVisitDomainRequest(1L,
                java.time.Instant.now().plus(java.time.Duration.ofHours(30)));

        assertThrows(com.safralogic.backend.shared.sync.ClientDateInFutureException.class,
                () -> service.execute(request));
        verify(savePort, never()).save(any());
    }

    @Test
    void should_ignoreTheDeviceClock_whenTheVisitWasAlreadyFinalized() {
        Visit visit = Visit.builder().id(1L).status(VisitStatus.FINALIZED).endTime(LocalTime.of(9, 0)).build();
        when(lockPort.findByIdForUpdate(1L)).thenReturn(Optional.of(visit));

        Visit result = service.execute(new FinalizeVisitDomainRequest(1L, java.time.Instant.now()));

        assertThat(result.getEndTime()).isEqualTo(LocalTime.of(9, 0));
        verify(savePort, never()).save(any());
    }

    /* Sem transação aberta o VisitLockPort recusa a chamada (MANDATORY): a trava só vale se a leitura e a gravação dividem a transação. */
    @Test
    void should_run_inside_one_transaction_so_the_row_lock_covers_the_save() {
        assertThat(FinalizeVisitService.class.isAnnotationPresent(org.springframework.transaction.annotation.Transactional.class))
                .as("FinalizeVisitService precisa de @Transactional").isTrue();
    }
}
