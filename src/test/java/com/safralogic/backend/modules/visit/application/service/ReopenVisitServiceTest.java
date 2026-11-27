package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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

import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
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

        Visit reopened = service.execute(1L);

        assertThat(reopened.getStatus()).isEqualTo(VisitStatus.OPEN);
        assertThat(reopened.getEndDate()).isNull();
        assertThat(reopened.getEndTime()).isNull();
    }

    @Test
    void reopen_ofAnOpenVisit_isRefusedAndSavesNothing() {
        when(lockPort.findByIdForUpdate(1L))
                .thenReturn(Optional.of(Visit.builder().id(1L).status(VisitStatus.OPEN).build()));

        assertThatThrownBy(() -> service.execute(1L)).isInstanceOf(IllegalStateException.class);
        verify(savePort, never()).save(any());
    }

    @Test
    void reopen_ofAMissingVisit_isNotFound() {
        when(lockPort.findByIdForUpdate(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.execute(9L)).isInstanceOf(VisitNotFoundException.class);
    }
}
