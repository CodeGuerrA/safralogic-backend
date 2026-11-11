package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitListPort;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

@ExtendWith(MockitoExtension.class)
class ListVisitsServiceTest {

    @Mock
    private VisitListPort listPort;
    @Mock
    private CycleFindPort cycleFindPort;

    @InjectMocks
    private ListVisitsService service;

    @Test
    void should_return_visits_of_active_cycle() {
        Pageable pageable = PageRequest.of(0, 20);
        Cycle activeCycle = Cycle.builder().id(10L).fieldId(5L).build();
        PageResult<Visit> page = new PageResult<>(List.of(Visit.builder().id(1L).fieldId(5L).cycleId(10L).build()), 1);

        when(cycleFindPort.findActiveByFieldId(5L)).thenReturn(Optional.of(activeCycle));
        when(listPort.findAllByCycleId(10L, new PageQuery(0, 20, List.of()))).thenReturn(page);

        Page<Visit> result = service.execute(5L, pageable);

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).getCycleId()).isEqualTo(10L);
    }

    @Test
    void should_return_empty_page_when_no_active_cycle() {
        Pageable pageable = PageRequest.of(0, 20);
        when(cycleFindPort.findActiveByFieldId(5L)).thenReturn(Optional.empty());

        Page<Visit> result = service.execute(5L, pageable);

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
        verifyNoInteractions(listPort);
    }
}
