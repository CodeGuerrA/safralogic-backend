package com.safralogic.backend.modules.ai.infrastructure.agent.tools.inventory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Choices;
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

    /**
     * O insumo achado ({@code item}) ou o texto para o modelo dizer à pessoa ({@code message}). Sem achado,
     * {@code candidates} são os rótulos únicos das opções ("Glifosato, fazenda Boa Vista" quando o nome se repete), e
     * cada um, de volta como texto, acha exatamente aquele insumo.
     */
    public record Resolution(StockItemView item, String message, List<String> candidates) {

        public Resolution(StockItemView item, String message) {
            this(item, message, List.of());
        }

        public boolean found() {
            return item != null;
        }
    }

    public Resolution resolve(String userId, String typedName) {
        if (NameRefs.isMissing(typedName)) {
            return new Resolution(null, "Pergunte à pessoa qual insumo ela quer.");
        }
        String typed = typedName.strip();
        Map<Long, String> farmNames = new HashMap<>();
        List<Function<StockItemView, String>> details = List.of(item -> {
            String farm = farmName(userId, item.farmId(), farmNames);
            return farm.isBlank() ? "" : NameRefs.named("fazenda", farm);
        });
        // A mesma regra de nome dos talhões e fazendas: sem acento, nome exato e o rótulo da opção aceito de volta.
        NameRefs.Lookup<StockItemView> lookup = NameRefs.find(typed, needle -> finder.findByName(userId, needle),
                StockItemView::name, StockItemView::itemId, details);
        if (lookup.found() != null) {
            return new Resolution(lookup.found(), null);
        }
        if (lookup.candidates().isEmpty()) {
            return new Resolution(null, "Não encontrei nenhum insumo com o nome '" + typed + "' no seu estoque. Nada foi gravado.");
        }
        List<String> labels = NameRefs.labelList(lookup.candidates().stream().limit(Choices.MAX_SUGGESTIONS).toList(),
                StockItemView::name, StockItemView::itemId, details);
        return new Resolution(null, "Encontrei mais de um insumo para '" + typed + "': "
                + String.join("; ", labels.stream().limit(CANDIDATES_SHOWN).toList())
                + ". Pergunte à pessoa qual deles ela quer, com o nome exato da opção. Nada foi gravado.", labels);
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
