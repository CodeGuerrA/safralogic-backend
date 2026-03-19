package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

@ExtendWith(MockitoExtension.class)
class DeleteVisitServiceTest {

    @Mock private VisitFindPort findPort;
    @Mock private VisitSavePort savePort;

    @InjectMocks
    private DeleteVisitService service;

    @Test
    void should_deactivate_visit_on_delete() {
        Visit visit = Visit.builder().id(1L).active(true).build();
        when(findPort.findById(1L)).thenReturn(Optional.of(visit));

        service.execute(1L);

        assertThat(visit.isActive()).isFalse();
        assertThat(visit.getDeactivatedAt()).isNotNull();
        verify(savePort).save(visit);
    }

    @Test
    void should_throw_VisitNotFoundException_when_not_found() {
        when(findPort.findById(99L)).thenReturn(Optional.empty());

        assertThrows(VisitNotFoundException.class, () -> service.execute(99L));
        verify(savePort, never()).save(any());
    }
}
