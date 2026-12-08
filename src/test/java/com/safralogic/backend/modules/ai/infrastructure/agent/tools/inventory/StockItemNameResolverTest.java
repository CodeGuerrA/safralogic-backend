package com.safralogic.backend.modules.ai.infrastructure.agent.tools.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.farm.application.facade.FarmReader;
import com.safralogic.backend.modules.inventory.application.facade.StockItemNameSearch;
import com.safralogic.backend.modules.inventory.domain.dto.StockItemView;

/** O insumo pelo nome que a pessoa digitou: o nome exato vale sem diferenciar maiúscula nem acento. */
class StockItemNameResolverTest {

    private static final String USER = "kc-dono";

    private final StockItemNameSearch finder = mock(StockItemNameSearch.class);
    private final StockItemNameResolver resolver = new StockItemNameResolver(finder, mock(FarmReader.class));
    private final FarmReader farms = mock(FarmReader.class);
    private final StockItemNameResolver resolverWithFarms = new StockItemNameResolver(finder, farms);

    private static StockItemView item(long id, String name) {
        return new StockItemView(id, 4L, name, null, null, BigDecimal.ONE, BigDecimal.ONE);
    }

    @Test
    void exactNameWithoutTheAccent_picksThatItem_insteadOfAskingWhichOne() {
        when(finder.findByName(USER, "sulfato de amonio"))
                .thenReturn(List.of(item(11L, "Sulfato de Amônio"), item(12L, "Sulfato de Amônio Granulado")));

        StockItemNameResolver.Resolution result = resolver.resolve(USER, "sulfato de amonio");

        assertThat(result.found()).isTrue();
        assertThat(result.item().itemId()).isEqualTo(11L);
    }
    /** O mesmo insumo em duas fazendas: as opções levam a fazenda, e cada rótulo, de volta como texto, acha o seu. */
    @Test
    void sameNameInTwoFarms_offersLabelsWithTheFarm_andEachLabelPicksItsItem() {
        when(farms.findFarmById(4L, USER)).thenReturn(com.safralogic.backend.modules.farm.domain.entity.Farm.builder()
                .id(4L).name("Boa Vista").build());
        when(farms.findFarmById(5L, USER)).thenReturn(com.safralogic.backend.modules.farm.domain.entity.Farm.builder()
                .id(5L).name("Esperança").build());
        StockItemView inEsperanca = new StockItemView(12L, 5L, "Glifosato", null, null, BigDecimal.ONE, BigDecimal.ONE);
        // A busca do banco não diferencia caixa (LOWER LIKE).
        when(finder.findByName(org.mockito.ArgumentMatchers.eq(USER), org.mockito.ArgumentMatchers.anyString()))
                .thenAnswer(call -> "glifosato".equalsIgnoreCase(call.getArgument(1))
                        ? List.of(item(11L, "Glifosato"), inEsperanca) : List.of());

        StockItemNameResolver.Resolution asked = resolverWithFarms.resolve(USER, "Glifosato");

        assertThat(asked.found()).isFalse();
        assertThat(asked.candidates()).containsExactly("Glifosato, fazenda Boa Vista", "Glifosato, fazenda Esperança");
        assertThat(resolverWithFarms.resolve(USER, "Glifosato, fazenda Boa Vista").item().itemId()).isEqualTo(11L);
        assertThat(resolverWithFarms.resolve(USER, "glifosato, fazenda esperanca").item().itemId()).isEqualTo(12L);
    }
}
