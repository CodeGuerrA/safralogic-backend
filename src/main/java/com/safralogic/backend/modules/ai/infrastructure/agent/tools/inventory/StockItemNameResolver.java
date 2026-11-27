package com.safralogic.backend.modules.ai.infrastructure.agent.tools.inventory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.agent.tools.NameRefs;
import com.safralogic.backend.modules.farm.application.facade.FarmReader;
import com.safralogic.backend.modules.inventory.application.facade.StockItemNameSearch;
import com.safralogic.backend.modules.inventory.domain.dto.StockItemView;

import lombok.RequiredArgsConstructor;

/**
 * Acha o insumo do usuário pelo nome que ele digitou no chat, como o resolvedor de talhão: um só, o de nome exato
 * entre vários, ou o aviso para a pessoa escolher (nada é gravado no insumo errado). A busca só alcança os insumos
 * do dono, porque a fachada filtra por ele.
 */
@Component
@RequiredArgsConstructor
public class StockItemNameResolver {

    /** Quantos nomes de insumo se mostram quando a pessoa precisa escolher entre vários. */
    private static final int CANDIDATES_SHOWN = 5;

    private final StockItemNameSearch finder;
    private final FarmReader farmReader;

    /** O insumo achado ({@code item}) ou o texto para o modelo dizer à pessoa ({@code message}). */
    public record Resolution(StockItemView item, String message) {

        public boolean found() {
            return item != null;
        }
    }

    public Resolution resolve(String userId, String typedName) {
        if (NameRefs.isMissing(typedName)) {
            return new Resolution(null, "Pergunte à pessoa qual insumo ela quer.");
        }
        String typed = typedName.strip();
        List<StockItemView> found = finder.findByName(userId, typed);
        if (found.size() == 1) {
            return new Resolution(found.get(0), null);
        }
        List<StockItemView> exact = found.stream()
                .filter(item -> item.name() != null && item.name().strip().equalsIgnoreCase(typed)).toList();
        if (exact.size() == 1) {
            return new Resolution(exact.get(0), null);
        }
        if (found.isEmpty()) {
            return new Resolution(null, "Não encontrei nenhum insumo com o nome '" + typed + "' no seu estoque. Nada foi gravado.");
        }
        Map<Long, String> farmNames = new HashMap<>();
        String names = found.stream().limit(CANDIDATES_SHOWN)
                .map(item -> item.name() + " (fazenda " + farmName(userId, item.farmId(), farmNames) + ")")
                .collect(Collectors.joining("; "));
        return new Resolution(null, "Encontrei mais de um insumo para '" + typed + "': " + names
                + ". Pergunte à pessoa qual deles ela quer. Nada foi gravado.");
    }

    /** O nome da fazenda do insumo, para o cartão; vazio se não der para ler. */
    public String farmNameOf(String userId, StockItemView item) {
        return farmName(userId, item.farmId(), new HashMap<>());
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
}
