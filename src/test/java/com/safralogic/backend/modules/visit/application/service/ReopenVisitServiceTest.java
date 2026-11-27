package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.domain.port.VisitLockPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

@ExtendWith(MockitoExtension.class)
class ReopenVisitServiceTest {

    @Mock private VisitLockPort lockPort;
    @Mock private VisitSavePort savePort;

    @InjectMocks private ReopenVisitService service;

    private static Visit finalized() {
        return Visit.builder().id(1L).status(VisitStatus.FINALIZED).endDate(LocalDate.of(2026, 11, 20))
                .endTime(LocalTime.of(10, 0)).build();
    }

    @Test
    void reopen_putsTheVisitBackToOpenWithoutTheEnd() {
        when(lockPort.findByIdForUpdate(1L)).thenReturn(Optional.of(finalized()));
        when(savePort.save(any())).thenAnswer(call -> call.getArgument(0));

        Visit reopened = service.execute(1L, LocalDate.of(2026, 11, 20), LocalTime.of(10, 0));

        assertThat(reopened.getStatus()).isEqualTo(VisitStatus.OPEN);
        assertThat(reopened.getEndDate()).isNull();
        assertThat(reopened.getEndTime()).isNull();
    }

    @Test
    void reopen_ofAnOpenVisit_isRefusedAndSavesNothing() {
        when(lockPort.findByIdForUpdate(1L))
                .thenReturn(Optional.of(Visit.builder().id(1L).status(VisitStatus.OPEN).build()));

        assertThatThrownBy(() -> service.execute(1L, null, null))
                .isInstanceOfSatisfying(VisitBusinessException.class,
                        e -> assertThat(e.getVisitErrorCode()).isEqualTo(VisitErrorCode.VISIT_FINISH_CHANGED));
        verify(savePort, never()).save(any());
    }

    @Test
    void reopen_ofAMissingVisit_isNotFound() {
        when(lockPort.findByIdForUpdate(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.execute(9L, null, null)).isInstanceOf(VisitNotFoundException.class);
    }

    @Test
    void reopen_ofAVisitFinishedAtAnotherTimeThanExpected_isRefusedAndSavesNothing() {
        when(lockPort.findByIdForUpdate(1L)).thenReturn(Optional.of(finalized()));

        assertThatThrownBy(() -> service.execute(1L, LocalDate.of(2026, 11, 20), LocalTime.of(11, 30)))
                .isInstanceOfSatisfying(VisitBusinessException.class,
                        e -> assertThat(e.getVisitErrorCode()).isEqualTo(VisitErrorCode.VISIT_FINISH_CHANGED));
        verify(savePort, never()).save(any());
    }

    /** A conferência do fim roda sobre a visita travada: a leitura com trava é a primeira operação, e a gravação vem depois. */
    @Test
    void reopen_locksTheVisitFirst_thenSaves() {
        Visit locked = finalized();
        when(lockPort.findByIdForUpdate(1L)).thenReturn(Optional.of(locked));
        when(savePort.save(any())).thenAnswer(call -> call.getArgument(0));

        service.execute(1L, LocalDate.of(2026, 11, 20), LocalTime.of(10, 0));

        org.mockito.InOrder order = inOrder(lockPort, savePort);
        order.verify(lockPort).findByIdForUpdate(1L);
        order.verify(savePort).save(locked);
        org.mockito.Mockito.verifyNoMoreInteractions(lockPort);
    }
}
