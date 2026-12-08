package com.safralogic.backend.modules.ai.infrastructure.agent.tools.inventory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Choices;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.NameRefs;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.InventoryItemToolResult;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.StockMovementToolResult;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.StockMovementsToolResult;
import com.safralogic.backend.modules.farm.application.facade.FarmReader;
import com.safralogic.backend.modules.inventory.application.facade.InventoryAssistantAccess;
import com.safralogic.backend.modules.inventory.application.facade.StockMovementEntry;
import com.safralogic.backend.modules.inventory.domain.dto.ItemSearch;
import com.safralogic.backend.modules.inventory.domain.dto.StockItemView;
import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;

import lombok.RequiredArgsConstructor;

/**
 * Estoque de insumos pelo chat: saldo e extrato de movimentos. Só leitura. O dono vem do contexto do servidor, a
 * fachada do estoque confere cada insumo e a lista sai sem identificador.
 */
@Component
@RequiredArgsConstructor
public class InventoryTools {

    private static final int PAGE_SIZE = 20;

    private final ToolCallEventBus toolCallEventBus;
    private final InventoryAssistantAccess inventory;
    private final FarmReader farmReader;
    private final StockItemNameResolver itemResolver;

    @Tool(description = """
            Lists the user's stock of inputs (insumos: seeds, fertilizers, soil correctives, pesticides) with the
            current balance, unit, minimum stock and status (Em dia, Abaixo do mínimo, Sem estoque), up to 20 items
            sorted by name. Read-only.
            Use for: "quanto tenho de glifosato?", "o que está acabando no estoque?", "meu estoque".
            Pass query with part of the input name when the user named one; pass belowMinimumOnly=true when the user
            asks only what is running low. Show a table; never show internal IDs.
            """)
    public List<InventoryItemToolResult> listInventoryItems(
            @ToolParam(required = false, description = "Part of the input name, e.g. 'glifosato'. Omit to list all.") String query,
            @ToolParam(required = false, description = "true to list only inputs below the minimum stock or out of stock.") Boolean belowMinimumOnly,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.LIST_INVENTORY_ITEMS, () -> {
            Map<Long, String> farmNames = new HashMap<>();
            return search(userId, query, Boolean.TRUE.equals(belowMinimumOnly)).stream()
                    .map(item -> toResult(item, farmName(userId, item.getFarmId(), farmNames))).toList();
        });
    }

    @Tool(description = """
            Shows the statement (extrato) of one input of the user's stock: purchases (Entrada), uses by operations
            (Saída), inventory adjustments and reversals, most recent first (up to 20), with the current balance.
            Read-only. Use for: "o que movimentou o glifosato?", "extrato do adubo NPK", "quando comprei sulfato?".
            Pass the input name, or the exact option text the user clicked ("Glifosato, fazenda Boa Vista"). If it
            matches several inputs, the options are shown to the user as buttons: ask, in one short sentence, which one.
            Never show internal IDs.
            """)
    public StockMovementsToolResult listStockMovements(
            @ToolParam(description = "The name of the input (insumo), e.g. 'Glifosato'.") String itemName,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.LIST_STOCK_MOVEMENTS, call -> {
            if (NameRefs.isMissing(itemName)) {
                return call.fail(StockMovementsToolResult.notice("Qual insumo você quer ver o extrato?"));
            }
            StockItemNameResolver.Resolution resolution = itemResolver.resolve(userId, itemName);
            if (!resolution.found()) {
                // Vários insumos: o quadro de botões, cada um com o pedido inteiro; nenhum: o aviso.
                return resolution.candidates().isEmpty()
                        ? call.fail(StockMovementsToolResult.notice(resolution.message()))
                        : StockMovementsToolResult.notice(Choices.offerLabels(toolCallEventBus, requestId, call,
                                "insumo", itemName, resolution.candidates(), resolution.message(),
                                label -> "Mostrar o extrato do insumo " + Choices.quote(label)));
            }
            StockItemView item = resolution.item();
            // A fachada confere o dono do insumo antes de abrir o extrato.
            List<StockMovementToolResult> movements = inventory
                    .listMovements(item.itemId(), userId, PageRequest.of(0, PAGE_SIZE,
                            Sort.by(Sort.Direction.DESC, "occurredOn", "id")))
                    .stream().map(InventoryTools::toResult).toList();
            return new StockMovementsToolResult(null, item.name(), InventoryLabels.unit(item.unit()),
                    item.balance(), movements);
        });
    }

    private List<InventoryItem> search(String userId, String name, boolean belowMinimumOnly) {
        return inventory.listItems(userId, new ItemSearch(null, NameRefs.isMissing(name) ? null : name.strip(),
                belowMinimumOnly), PageRequest.of(0, PAGE_SIZE, Sort.by("name"))).getContent();
    }

    private String farmName(String userId, Long farmId, Map<Long, String> cache) {
        if (farmId == null) {
            return "";
        }
        return cache.computeIfAbsent(farmId, id -> {
            try {
                String name = farmReader.findFarmById(id, userId).getName();
                return name == null ? "" : name;
            } catch (RuntimeException e) {
                return "";
            }
        });
    }

    private static InventoryItemToolResult toResult(InventoryItem item, String farmName) {
        return new InventoryItemToolResult(item.getName(), InventoryLabels.category(item.getCategory()),
                InventoryLabels.unit(item.getUnit()), item.getBalance(), item.getMinimumBalance(),
                InventoryLabels.status(item.status()), farmName);
    }

    private static StockMovementToolResult toResult(StockMovementEntry entry) {
        StockMovement movement = entry.movement();
        return new StockMovementToolResult(movement.getOccurredOn(), InventoryLabels.movement(movement.getType()),
                movement.getQuantity(), movement.getUnitCost(), movement.getTotalCost(), movement.getNote());
    }
}
