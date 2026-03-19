package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;

import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitListPort;

@ExtendWith(MockitoExtension.class)
class ListVisitsServiceTest {

    @Mock private VisitListPort listPort;

    @InjectMocks
    private ListVisitsService service;

    @Test
    void should_return_page_of_visits_for_field() {
        Pageable pageable = PageRequest.of(0, 20);
        Page<Visit> page = new PageImpl<>(List.of(Visit.builder().id(1L).fieldId(5L).build()));

        when(listPort.findAllByFieldId(5L, pageable)).thenReturn(page);

        Page<Visit> result = service.execute(5L, pageable);

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).getFieldId()).isEqualTo(5L);
    }

    @Test
    void should_return_empty_page_when_no_visits() {
        Pageable pageable = PageRequest.of(0, 20);
        when(listPort.findAllByFieldId(5L, pageable)).thenReturn(Page.empty());

        Page<Visit> result = service.execute(5L, pageable);

        assertThat(result.isEmpty()).isTrue();
    }
}
