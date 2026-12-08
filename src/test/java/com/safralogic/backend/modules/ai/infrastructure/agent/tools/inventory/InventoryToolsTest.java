package com.safralogic.backend.modules.ai.infrastructure.agent.tools.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.InventoryItemToolResult;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.StockMovementsToolResult;
import com.safralogic.backend.modules.farm.application.facade.FarmReader;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.inventory.application.facade.InventoryAssistantAccess;
import com.safralogic.backend.modules.inventory.application.facade.StockMovementEntry;
import com.safralogic.backend.modules.inventory.application.facade.StockItemNameSearch;
import com.safralogic.backend.modules.inventory.domain.dto.ItemSearch;
import com.safralogic.backend.modules.inventory.domain.dto.StockItemView;
import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;
import com.safralogic.backend.modules.inventory.domain.enums.InputCategory;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryUnit;
import com.safralogic.backend.modules.inventory.domain.enums.MovementType;

/** Estoque pelo chat: só leitura, só do usuário do contexto, sem identificador para o modelo. */
class InventoryToolsTest {

    private static final String USER = "kc-dono";

    private final InventoryAssistantAccess inventory = mock(InventoryAssistantAccess.class);
    private final FarmReader farms = mock(FarmReader.class);
    private final List<String> events = new java.util.ArrayList<>();
    private final ToolCallEventBus bus = new ToolCallEventBus() {
        @Override
        public void emit(String requestId, String eventJson) {
            events.add(eventJson);
        }
    };
    /** A busca por nome do estoque, sobre a mesma listagem que os testes simulam. */
    private final StockItemNameSearch finder = (userId, name) -> inventory
            .listItems(userId, new ItemSearch(null, name, false), org.springframework.data.domain.PageRequest.of(0, 20))
            .getContent().stream().map(StockItemView::of).toList();
    private final InventoryTools tools = new InventoryTools(bus, inventory, farms,
            new StockItemNameResolver(finder, farms));
    private final ToolContext context = new ToolContext(ExtractUtils.toolContext("req-1", USER));

    private static InventoryItem item(long id, String name, String balance, String minimum) {
        return InventoryItem.builder().id(id).farmId(4L).userId(USER).name(name).category(InputCategory.PESTICIDE)
                .unit(InventoryUnit.L).balance(new BigDecimal(balance)).minimumBalance(new BigDecimal(minimum)).build();
    }

    @Test
    void listInventoryItems_searchesTheContextUserWithTheFiltersGiven_andNeverExposesIds() throws Exception {
        when(farms.findFarmById(4L, USER)).thenReturn(Farm.builder().id(4L).name("Boa Vista").build());
        when(inventory.listItems(eq(USER), any(ItemSearch.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(item(11L, "Glifosato", "5.000", "10.000"))));

        List<InventoryItemToolResult> result = tools.listInventoryItems("glifo", true, context);

        ArgumentCaptor<ItemSearch> search = ArgumentCaptor.forClass(ItemSearch.class);
        ArgumentCaptor<Pageable> page = ArgumentCaptor.forClass(Pageable.class);
        verify(inventory).listItems(eq(USER), search.capture(), page.capture());
        assertThat(search.getValue().name()).isEqualTo("glifo");
        assertThat(search.getValue().belowMinimumOnly()).isTrue();
        assertThat(search.getValue().farmId()).isNull();
        assertThat(page.getValue().getPageSize()).isEqualTo(20);
        assertThat(result).singleElement().satisfies(found -> {
            assertThat(found.name()).isEqualTo("Glifosato");
            assertThat(found.status()).isEqualTo("Abaixo do mínimo");
            assertThat(found.unit()).isEqualTo("L");
            assertThat(found.category()).isEqualTo("Defensivo");
            assertThat(found.farmName()).isEqualTo("Boa Vista");
        });
        assertThat(new ObjectMapper().writeValueAsString(result)).doesNotContain("\"id\"").doesNotContain("11");
    }

    @Test
    void listInventoryItems_withoutFilters_asksEverythingOfTheUser() {
        when(inventory.listItems(eq(USER), any(ItemSearch.class), any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        assertThat(tools.listInventoryItems(null, null, context)).isEmpty();

        ArgumentCaptor<ItemSearch> search = ArgumentCaptor.forClass(ItemSearch.class);
        verify(inventory).listItems(eq(USER), search.capture(), any(Pageable.class));
        assertThat(search.getValue().name()).isNull();
        assertThat(search.getValue().belowMinimumOnly()).isFalse();
    }

    @Test
    void listStockMovements_oneItem_readsItsExtractForTheContextUser() {
        when(farms.findFarmById(4L, USER)).thenReturn(Farm.builder().id(4L).name("Boa Vista").build());
        when(inventory.listItems(eq(USER), any(ItemSearch.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(item(11L, "Glifosato", "5.000", "1.000"))));
        StockMovement entry = StockMovement.builder().id(1L).itemId(11L).type(MovementType.ENTRY)
                .quantity(new BigDecimal("20.000")).unitCost(new BigDecimal("18.5000")).totalCost(new BigDecimal("370.00"))
                .occurredOn(LocalDate.of(2026, 11, 20)).note("Compra").build();
        when(inventory.listMovements(eq(11L), eq(USER), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(new StockMovementEntry(entry, null))));

        StockMovementsToolResult result = tools.listStockMovements("Glifosato", context);

        assertThat(result.itemName()).isEqualTo("Glifosato");
        assertThat(result.balance()).isEqualByComparingTo("5.000");
        assertThat(result.movements()).singleElement().satisfies(movement -> {
            assertThat(movement.type()).isEqualTo("Entrada");
            assertThat(movement.quantity()).isEqualByComparingTo("20");
            assertThat(movement.note()).isEqualTo("Compra");
        });
    }

    @Test
    void listStockMovements_severalItems_asksWhichOne_andReadsNoExtract() {
        when(farms.findFarmById(4L, USER)).thenReturn(Farm.builder().id(4L).name("Boa Vista").build());
        when(inventory.listItems(eq(USER), any(ItemSearch.class), any(Pageable.class))).thenReturn(new PageImpl<>(
                List.of(item(11L, "Glifosato", "5", "1"), item(12L, "Glifosato Plus", "2", "1"))));

        StockMovementsToolResult result = tools.listStockMovements("glifo", context);

        assertThat(result.message()).contains("botões");
        assertThat(events).anyMatch(event -> event.contains("\"event\":\"choices\"")
                && event.contains("\"value\":\"Mostrar o extrato do insumo \\\"Glifosato\\\"\"")
                && event.contains("\"value\":\"Mostrar o extrato do insumo \\\"Glifosato Plus\\\"\""));
        assertThat(result.movements()).isEmpty();
        verify(inventory, never()).listMovements(any(), any(), any());
    }

    /** O nome exato sem acento ("sulfato de amonio") escolhe o insumo, em vez de perguntar qual dos dois. */
    @Test
    void listStockMovements_exactNameWithoutTheAccent_readsThatItemsExtract() {
        when(inventory.listItems(eq(USER), any(ItemSearch.class), any(Pageable.class))).thenReturn(new PageImpl<>(
                List.of(item(11L, "Sulfato de Amônio", "5", "1"), item(12L, "Sulfato de Amônio Granulado", "2", "1"))));
        when(inventory.listMovements(eq(11L), eq(USER), any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        StockMovementsToolResult result = tools.listStockMovements("sulfato de amonio", context);

        assertThat(result.itemName()).isEqualTo("Sulfato de Amônio");
        verify(inventory).listMovements(eq(11L), eq(USER), any(Pageable.class));
    }

    /**
     * O mesmo insumo em duas fazendas: os botões levam a fazenda no rótulo e no pedido, e o rótulo mandado de volta
     * como texto acha exatamente aquele insumo, sem cair na busca do banco (que não acha "Glifosato, fazenda X").
     */
    @Test
    void listStockMovements_sameInputInTwoFarms_buttonsCarryTheFarm_andTheClickedLabelReadsThatExtract() {
        when(farms.findFarmById(4L, USER)).thenReturn(Farm.builder().id(4L).name("Boa Vista").build());
        when(farms.findFarmById(5L, USER)).thenReturn(Farm.builder().id(5L).name("Esperança").build());
        InventoryItem inBoaVista = item(11L, "Glifosato", "5", "1");
        InventoryItem inEsperanca = InventoryItem.builder().id(12L).farmId(5L).userId(USER).name("Glifosato")
                .category(InputCategory.PESTICIDE).unit(InventoryUnit.L).balance(new BigDecimal("2"))
                .minimumBalance(BigDecimal.ONE).build();
        when(inventory.listItems(eq(USER), any(ItemSearch.class), any(Pageable.class))).thenAnswer(call -> {
            ItemSearch search = call.getArgument(1);
            return new PageImpl<>("Glifosato".equalsIgnoreCase(search.name()) ? List.of(inBoaVista, inEsperanca)
                    : List.of());
        });
        when(inventory.listMovements(eq(12L), eq(USER), any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        StockMovementsToolResult asked = tools.listStockMovements("Glifosato", context);

        assertThat(asked.movements()).isEmpty();
        assertThat(events).anyMatch(event -> event.contains(
                "\"value\":\"Mostrar o extrato do insumo \\\"Glifosato, fazenda Esperança\\\"\""));
        verify(inventory, never()).listMovements(any(), any(), any());

        StockMovementsToolResult clicked = tools.listStockMovements("Glifosato, fazenda Esperança", context);

        assertThat(clicked.itemName()).isEqualTo("Glifosato");
        assertThat(clicked.balance()).isEqualByComparingTo("2");
        verify(inventory).listMovements(eq(12L), eq(USER), any(Pageable.class));
    }

    @Test
    void listStockMovements_noItem_saysSo() {
        when(inventory.listItems(eq(USER), any(ItemSearch.class), any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        assertThat(tools.listStockMovements("xyz", context).message()).contains("Não encontrei").contains("xyz");
        verify(inventory, never()).listMovements(any(), any(), any());
    }

    @Test
    void anotherUsersStock_isNeverAsked() {
        when(inventory.listItems(eq("kc-outro"), any(ItemSearch.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(item(99L, "Segredo", "1", "1"))));
        when(inventory.listItems(eq(USER), any(ItemSearch.class), any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        assertThat(tools.listInventoryItems("Segredo", null, context)).isEmpty();
        assertThat(tools.listStockMovements("Segredo", context).message()).contains("Não encontrei");
        verify(inventory, never()).listItems(eq("kc-outro"), any(), any());
        verify(inventory, never()).listMovements(any(), eq("kc-outro"), any());
    }

    @Test
    void withoutUserInTheContext_nothingIsRead() {
        ToolContext withoutUser = new ToolContext(Map.of("requestId", "req-1"));

        assertThatThrownBy(() -> tools.listInventoryItems(null, null, withoutUser)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> tools.listStockMovements("x", withoutUser)).isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(inventory);
    }
}
