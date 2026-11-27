package com.safralogic.backend.modules.inventory.application.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.inventory.application.service.ListInventoryItemsService;
import com.safralogic.backend.modules.inventory.domain.dto.ItemSearch;
import com.safralogic.backend.modules.inventory.domain.dto.StockItemView;
import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.enums.InputCategory;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryUnit;

class InventoryQueryFacadeTest {

    private static final String USER = "user-1";

    private final ListInventoryItemsService listService = mock(ListInventoryItemsService.class);
    private final InventoryQueryFacade facade = new InventoryQueryFacade(listService);

    @Test
    void findByName_searchesTheCallersItemsByNameAndShowsThemAsViews() {
        InventoryItem item = InventoryItem.builder().id(7L).farmId(2L).userId(USER).name("Ureia")
                .category(InputCategory.FERTILIZER).unit(InventoryUnit.KG).balance(new BigDecimal("120.000"))
                .averageCost(new BigDecimal("3.5000")).build();
        Page<InventoryItem> page = new PageImpl<>(List.of(item));
        when(listService.execute(eq(USER), any(ItemSearch.class), any(Pageable.class))).thenReturn(page);

        List<StockItemView> views = facade.findByName(USER, "ure");

        ArgumentCaptor<ItemSearch> search = ArgumentCaptor.forClass(ItemSearch.class);
        verify(listService).execute(eq(USER), search.capture(), any(Pageable.class));
        assertThat(search.getValue().name()).isEqualTo("ure");
        assertThat(search.getValue().belowMinimumOnly()).isFalse();
        assertThat(views).singleElement().satisfies(view -> {
            assertThat(view.itemId()).isEqualTo(7L);
            assertThat(view.name()).isEqualTo("Ureia");
            assertThat(view.balance()).isEqualByComparingTo("120");
            assertThat(view.averageCost()).isEqualByComparingTo("3.5");
        });
    }

    @Test
    void findByName_returnsNothingWhenNoItemMatches() {
        when(listService.execute(eq(USER), any(ItemSearch.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        assertThat(facade.findByName(USER, "nada")).isEmpty();
    }

    @Test
    void findByName_asksForOnePageOfTwentySortedByName() {
        when(listService.execute(eq(USER), any(ItemSearch.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        facade.findByName(USER, "ure");

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(listService).execute(eq(USER), any(ItemSearch.class), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isZero();
        assertThat(pageable.getValue().getPageSize()).isEqualTo(20);
        assertThat(pageable.getValue().getSort().getOrderFor("name")).isNotNull();
    }
}
