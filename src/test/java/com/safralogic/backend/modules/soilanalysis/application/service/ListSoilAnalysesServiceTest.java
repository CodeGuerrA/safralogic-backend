package com.safralogic.backend.modules.soilanalysis.application.service;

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
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisListPort;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

@ExtendWith(MockitoExtension.class)
class ListSoilAnalysesServiceTest {

    @Mock private SoilAnalysisListPort listPort;
    @Mock private CycleFindPort cycleFindPort;

    @InjectMocks private ListSoilAnalysesService service;

    private final Pageable pageable = PageRequest.of(0, 20);

    @Test
    void should_returnEmptyPage_when_fieldHasNoActiveCycle() {
        when(cycleFindPort.findActiveByFieldId(5L)).thenReturn(Optional.empty());

        Page<SoilAnalysis> result = service.execute(5L, pageable);

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
        verifyNoInteractions(listPort);
    }

    @Test
    void should_listByCycleOrLinkedField_when_fieldHasAnActiveCycle() {
        PageResult<SoilAnalysis> page = new PageResult<>(List.of(SoilAnalysis.builder().id(1L).build()), 1);
        when(cycleFindPort.findActiveByFieldId(5L)).thenReturn(Optional.of(Cycle.builder().id(10L).build()));
        when(listPort.listByCycleOrLinkedField(10L, 5L, new PageQuery(0, 20, List.of()))).thenReturn(page);

        Page<SoilAnalysis> result = service.execute(5L, pageable);

        assertThat(result.getContent()).isEqualTo(page.content());
        assertThat(result.getTotalElements()).isEqualTo(1);
    }
}
