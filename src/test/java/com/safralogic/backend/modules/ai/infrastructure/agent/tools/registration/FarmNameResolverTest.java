package com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.farm.application.facade.FarmNameLookup;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Choices;
import com.safralogic.backend.modules.producer.application.facade.ProducerReader;

class FarmNameResolverTest {

    private static final String USER = "kc-dono";

    private final FarmNameLookup lookup = mock(FarmNameLookup.class);
    private final ProducerReader producerReader = mock(ProducerReader.class);
    private final FarmNameResolver resolver = new FarmNameResolver(lookup, producerReader);

    private static List<Farm> farms(int count) {
        return IntStream.rangeClosed(1, count).mapToObj(i -> Farm.builder().id((long) i).name("Fazenda " + i).build())
                .toList();
    }

    @Test
    void resolve_blankNameWithOneFarm_usesIt() {
        when(lookup.listFarms(USER, Choices.MAX_SUGGESTIONS)).thenReturn(farms(1));

        FarmNameResolver.Resolution result = resolver.resolve(USER, "  ");

        assertThat(result.found()).isTrue();
        assertThat(result.farm().getName()).isEqualTo("Fazenda 1");
    }

    @Test
    void resolve_nullNameWithThreeFarms_asksWhichOneWithThreeCandidates() {
        when(lookup.listFarms(USER, Choices.MAX_SUGGESTIONS)).thenReturn(farms(3));

        FarmNameResolver.Resolution result = resolver.resolve(USER, null);

        assertThat(result.found()).isFalse();
        assertThat(result.message()).isEqualTo("Qual fazenda você quer usar?");
        assertThat(result.candidates()).containsExactly("Fazenda 1", "Fazenda 2", "Fazenda 3");
    }

    @Test
    void resolve_blankNameWithTwelveFarms_offersAtMostTen() {
        when(lookup.listFarms(USER, Choices.MAX_SUGGESTIONS)).thenReturn(farms(12));

        FarmNameResolver.Resolution result = resolver.resolve(USER, "");

        assertThat(result.found()).isFalse();
        assertThat(result.candidates()).hasSize(Choices.MAX_SUGGESTIONS);
    }

    /**
     * A busca do banco ({@code LOWER(name) LIKE}) diferencia acento: "Sao Joao" não acha "São João". A fazenda tem de
     * ser achada do mesmo jeito, senão o chat volta aos botões a cada clique.
     */
    @Test
    void resolve_nameWithoutTheAccent_findsTheFarmTheDatabaseSearchMissed() {
        Farm saoJoao = Farm.builder().id(1L).name("Fazenda São João").build();
        when(lookup.listFarms(USER, FarmNameResolver.OWN_FARMS_SCANNED))
                .thenReturn(List.of(saoJoao, Farm.builder().id(2L).name("Boa Vista").build()));
        when(lookup.searchFarmsByName("Fazenda Sao Joao", USER)).thenReturn(List.of());

        FarmNameResolver.Resolution result = resolver.resolve(USER, "Fazenda Sao Joao");

        assertThat(result.found()).isTrue();
        assertThat(result.farm().getId()).isEqualTo(1L);
    }

    /** O banco acha só a parecida ("Sao Joao 2"); o nome exato sem acento ("São João") é o que vale. */
    @Test
    void resolve_exactNameWithoutTheAccent_winsOverALongerNameTheDatabaseFound() {
        Farm saoJoao = Farm.builder().id(1L).name("São João").build();
        Farm saoJoao2 = Farm.builder().id(3L).name("Sao Joao 2").build();
        when(lookup.listFarms(USER, FarmNameResolver.OWN_FARMS_SCANNED)).thenReturn(List.of(saoJoao, saoJoao2));
        when(lookup.searchFarmsByName("Sao Joao", USER)).thenReturn(List.of(saoJoao2));

        FarmNameResolver.Resolution result = resolver.resolve(USER, "Sao Joao");

        assertThat(result.found()).isTrue();
        assertThat(result.farm().getId()).isEqualTo(1L);
    }

    @Test
    void resolve_blankNameWithoutFarms_onlyTheNotice() {
        when(lookup.listFarms(USER, Choices.MAX_SUGGESTIONS)).thenReturn(List.of());

        FarmNameResolver.Resolution result = resolver.resolve(USER, " ");

        assertThat(result.found()).isFalse();
        assertThat(result.candidates()).isEmpty();
        assertThat(result.message()).isEqualTo("Você não tem nenhuma fazenda cadastrada.");
    }
}
