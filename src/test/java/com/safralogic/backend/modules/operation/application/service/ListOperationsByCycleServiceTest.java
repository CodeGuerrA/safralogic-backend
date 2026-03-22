package com.safralogic.backend.modules.operation.application.service;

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

import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.port.OperationListPort;

@ExtendWith(MockitoExtension.class)
class ListOperationsByCycleServiceTest {

    @Mock private OperationListPort listPort;

    @InjectMocks
    private ListOperationsByCycleService service;

    @Test
    void should_return_page_of_operations_for_cycle() {
        Pageable pageable = PageRequest.of(0, 20);
        Page<Operation> page = new PageImpl<>(List.of(Operation.builder().id(1L).cycleId(7L).build()));
        when(listPort.listByCycleId(7L, pageable)).thenReturn(page);

        Page<Operation> result = service.execute(7L, pageable);

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).getCycleId()).isEqualTo(7L);
    }

    @Test
    void should_return_empty_page_when_no_operations_for_cycle() {
        Pageable pageable = PageRequest.of(0, 20);
        when(listPort.listByCycleId(7L, pageable)).thenReturn(Page.empty());

        Page<Operation> result = service.execute(7L, pageable);

        assertThat(result.isEmpty()).isTrue();
    }
}
