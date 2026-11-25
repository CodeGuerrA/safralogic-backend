package com.safralogic.backend.modules.farm.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.LongStream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;

/** A contagem agrupada que o produtor pede ao módulo de fazendas: só fazendas ativas, uma linha por produtor. */
@DataJpaTest
@Import(FarmCountsByProducerAdapter.class)
class FarmCountsByProducerAdapterTest {

    @Autowired private FarmCountsByProducerAdapter counts;
    @Autowired private TestEntityManager em;

    private void farm(Long producerId, String name, boolean active) {
        em.persist(FarmJpaEntity.builder().name(name).city("C").state("ST").producerId(producerId).userId("ana")
                .active(active).build());
    }

    @Test
    void countsOnlyActiveFarms_groupedByProducer_andOmitsProducersWithoutFarms() {
        farm(1L, "A1", true);
        farm(1L, "A2", true);
        farm(1L, "A3", false);
        farm(2L, "B1", true);
        farm(3L, "C1", false);
        em.flush();
        em.clear();

        assertThat(counts.countActiveByProducerIds(List.of(1L, 2L, 3L, 4L))).containsOnly(entry(1L, 2), entry(2L, 1));
    }

    @Test
    void ignoresProducersOutsideTheRequestedIds() {
        farm(1L, "A1", true);
        farm(2L, "B1", true);
        em.flush();
        em.clear();

        assertThat(counts.countActiveByProducerIds(List.of(2L))).containsOnlyKeys(2L);
    }

    @Test
    void emptyIds_returnEmptyMap() {
        assertThat(counts.countActiveByProducerIds(List.of())).isEmpty();
    }

    @Test
    void manyIds_areCountedInBatches_andRepeatedIdsDoNotDoubleTheCount() {
        farm(5L, "P5", true);
        farm(1_500L, "P1500a", true);
        farm(1_500L, "P1500b", true);
        farm(2_400L, "P2400", true);
        em.flush();
        em.clear();
        List<Long> ids = LongStream.rangeClosed(1, 2_500).boxed().collect(Collectors.toCollection(ArrayList::new));
        ids.add(1_500L);

        assertThat(counts.countActiveByProducerIds(ids)).containsOnly(entry(5L, 1), entry(1_500L, 2), entry(2_400L, 1));
    }
}
