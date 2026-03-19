package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;

@ExtendWith(MockitoExtension.class)
class FindVisitServiceTest {

    @Mock private VisitFindPort findPort;

    @InjectMocks
    private FindVisitService service;

    @Test
    void should_return_visit_when_found() {
        Visit visit = Visit.builder().id(1L).title("Monitoramento").build();
        when(findPort.findById(1L)).thenReturn(Optional.of(visit));

        Visit result = service.execute(1L);

        assertThat(result.getId()).isEqualTo(1L);
    }

    @Test
    void should_throw_VisitNotFoundException_when_not_found() {
        when(findPort.findById(99L)).thenReturn(Optional.empty());

        assertThrows(VisitNotFoundException.class, () -> service.execute(99L));
    }
}
