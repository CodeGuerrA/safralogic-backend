package com.safralogic.backend.modules.operation.application.service;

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
import com.safralogic.backend.modules.cycle.domain.port.ActiveCycleFindPort;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.port.OperationByCycleListPort;
import com.safralogic.backend.modules.operation.domain.port.OperationByUserListPort;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

@ExtendWith(MockitoExtension.class)
class ListOperationServiceTest {

    @Mock private OperationByUserListPort userListPort;
    @Mock private OperationByCycleListPort cycleListPort;
    @Mock private ActiveCycleFindPort cycleFindPort;

    @InjectMocks private ListOperationService service;

    private final Pageable pageable = PageRequest.of(0, 20);

    @Test
    void should_returnEmptyPage_when_fieldHasNoActiveCycle() {
        when(cycleFindPort.findActiveByFieldId(5L)).thenReturn(Optional.empty());

        Page<Operation> result = service.execute(5L, "user-1", pageable);

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
        verifyNoInteractions(userListPort, cycleListPort);
    }

    @Test
    void should_listTheActiveCycleOperations_when_fieldHasOne() {
        PageResult<Operation> page = new PageResult<>(List.of(Operation.builder().id(1L).build()), 1);
        when(cycleFindPort.findActiveByFieldId(5L)).thenReturn(Optional.of(Cycle.builder().id(10L).build()));
        when(cycleListPort.listByCycleId(10L, new PageQuery(0, 20, List.of()))).thenReturn(page);

        Page<Operation> result = service.execute(5L, "user-1", pageable);

        assertThat(result.getContent()).isEqualTo(page.content());
        assertThat(result.getTotalElements()).isEqualTo(1);
    }
}
