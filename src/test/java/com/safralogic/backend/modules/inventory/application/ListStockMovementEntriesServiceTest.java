package com.safralogic.backend.modules.inventory.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.inventory.application.service.ListStockMovementEntriesService;
import com.safralogic.backend.modules.inventory.application.facade.StockMovementEntry;
import com.safralogic.backend.modules.inventory.application.service.ListStockMovementsService;
import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;
import com.safralogic.backend.modules.inventory.domain.enums.MovementType;
import com.safralogic.backend.modules.operation.application.facade.OperationSummaryLookup;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationSummary;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;

/** O extrato com a operação de cada saída: uma consulta para a página inteira, nunca uma por linha. */
class ListStockMovementEntriesServiceTest {

    private final ListStockMovementsService movements = mock(ListStockMovementsService.class);
    private final OperationSummaryLookup lookup = mock(OperationSummaryLookup.class);
    private final ListStockMovementEntriesService service = new ListStockMovementEntriesService(movements, lookup);
    private final Pageable pageable = PageRequest.of(0, 20);

    private static StockMovement movement(long id, MovementType type, Long operationId) {
        return StockMovement.builder().id(id).itemId(1L).type(type).quantity(BigDecimal.TEN).unitCost(BigDecimal.ONE)
                .totalCost(BigDecimal.TEN).occurredOn(LocalDate.of(2026, 11, 16)).operationId(operationId).build();
    }

    @Test
    void thePageIsEnriched_withASingleLookupOfTheDistinctOperationIds() {
        when(movements.execute(1L, "ana", pageable)).thenReturn(new PageImpl<>(List.of(
                movement(1, MovementType.OUTPUT, 12L), movement(2, MovementType.OUTPUT, 12L),
                movement(3, MovementType.ENTRY, null), movement(4, MovementType.OUTPUT, 13L))));
        OperationSummary twelve = new OperationSummary(12L, OperationType.FERTILIZING, LocalDate.of(2026, 11, 16), 1L,
                "Talhão 01");
        when(lookup.summariesByIds(any(), org.mockito.ArgumentMatchers.eq("ana"))).thenReturn(List.of(twelve));

        List<StockMovementEntry> page = service.execute(1L, "ana", pageable).getContent();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<Long>> ids = ArgumentCaptor.forClass(Collection.class);
        verify(lookup, times(1)).summariesByIds(ids.capture(), org.mockito.ArgumentMatchers.eq("ana"));
        assertThat(ids.getValue()).containsExactlyInAnyOrder(12L, 13L);
        assertThat(page.get(0).operation()).isEqualTo(twelve);
        assertThat(page.get(1).operation()).isEqualTo(twelve);
        assertThat(page.get(2).operation()).isNull(); // compra: nunca teve operação
        assertThat(page.get(3).operation()).isNull(); // 13 já foi excluída: o id fica, o resumo não
        assertThat(page.get(3).movement().getOperationId()).isEqualTo(13L);
    }

    @Test
    void aPageWithoutOperations_doesNotCallTheLookup() {
        when(movements.execute(1L, "ana", pageable))
                .thenReturn(new PageImpl<>(List.of(movement(3, MovementType.ENTRY, null))));

        assertThat(service.execute(1L, "ana", pageable).getContent()).hasSize(1);
        verify(lookup, never()).summariesByIds(any(), any());
    }
}
