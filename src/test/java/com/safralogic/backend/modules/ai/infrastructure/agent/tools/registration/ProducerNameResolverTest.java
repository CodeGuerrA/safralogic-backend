package com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Choices;
import com.safralogic.backend.modules.producer.application.facade.ProducerNameLookup;
import com.safralogic.backend.modules.producer.domain.entity.Producer;

class ProducerNameResolverTest {

    private static final String USER = "kc-dono";

    private final ProducerNameLookup lookup = mock(ProducerNameLookup.class);
    private final ProducerNameResolver resolver = new ProducerNameResolver(lookup);

    private static List<Producer> producers(int count) {
        return IntStream.rangeClosed(1, count)
                .mapToObj(i -> Producer.builder().id((long) i).name("Produtor " + i).build()).toList();
    }

    @Test
    void resolve_blankNameWithOneProducer_usesIt() {
        when(lookup.listProducers(USER, Choices.MAX_SUGGESTIONS)).thenReturn(producers(1));

        ProducerNameResolver.Resolution result = resolver.resolve(USER, "  ");

        assertThat(result.found()).isTrue();
        assertThat(result.producer().getName()).isEqualTo("Produtor 1");
    }

    @Test
    void resolve_nullNameWithThreeProducers_asksWhichOneWithThreeCandidates() {
        when(lookup.listProducers(USER, Choices.MAX_SUGGESTIONS)).thenReturn(producers(3));

        ProducerNameResolver.Resolution result = resolver.resolve(USER, null);

        assertThat(result.found()).isFalse();
        assertThat(result.message()).isEqualTo("Qual produtor você quer usar?");
        assertThat(result.candidates()).containsExactly("Produtor 1", "Produtor 2", "Produtor 3");
    }

    @Test
    void resolve_blankNameWithTwelveProducers_offersAtMostTen() {
        when(lookup.listProducers(USER, Choices.MAX_SUGGESTIONS)).thenReturn(producers(12));

        ProducerNameResolver.Resolution result = resolver.resolve(USER, "");

        assertThat(result.found()).isFalse();
        assertThat(result.candidates()).hasSize(Choices.MAX_SUGGESTIONS);
    }

    @Test
    void resolve_blankNameWithoutProducers_onlyTheNotice() {
        when(lookup.listProducers(USER, Choices.MAX_SUGGESTIONS)).thenReturn(List.of());

        ProducerNameResolver.Resolution result = resolver.resolve(USER, " ");

        assertThat(result.found()).isFalse();
        assertThat(result.candidates()).isEmpty();
        assertThat(result.message()).isEqualTo("Você não tem nenhum produtor cadastrado.");
    }
}
