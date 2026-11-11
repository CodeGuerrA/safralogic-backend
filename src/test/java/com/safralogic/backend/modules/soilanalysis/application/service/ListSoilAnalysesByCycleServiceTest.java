package com.safralogic.backend.modules.soilanalysis.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisListPort;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

@ExtendWith(MockitoExtension.class)
class ListSoilAnalysesByCycleServiceTest {

    @Mock private SoilAnalysisListPort listPort;

    @InjectMocks
    private ListSoilAnalysesByCycleService service;

    @Test
    void should_return_page_of_analyses_for_cycle() {
        Pageable pageable = PageRequest.of(0, 20);
        PageResult<SoilAnalysis> page = new PageResult<>(
                List.of(SoilAnalysis.builder().id(1L).cycleId(7L).build()), 1);
        when(listPort.listByCycle(7L, new PageQuery(0, 20, List.of()))).thenReturn(page);

        Page<SoilAnalysis> result = service.execute(7L, pageable);

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).getCycleId()).isEqualTo(7L);
    }

    @Test
    void should_return_empty_page_when_no_analyses_for_cycle() {
        Pageable pageable = PageRequest.of(0, 20);
        when(listPort.listByCycle(7L, new PageQuery(0, 20, List.of()))).thenReturn(new PageResult<>(List.of(), 0));

        Page<SoilAnalysis> result = service.execute(7L, pageable);

        assertThat(result.isEmpty()).isTrue();
    }
}
