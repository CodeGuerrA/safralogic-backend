package com.safralogic.backend.modules.field.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.LongStream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;

/** A contagem agrupada que a fazenda pede ao módulo de talhões: só talhões ativos, uma linha por fazenda. */
@DataJpaTest
@Import(FieldCountsByFarmAdapter.class)
class FieldCountsByFarmAdapterTest {

    @Autowired private FieldCountsByFarmAdapter counts;
    @Autowired private TestEntityManager em;

    private void field(Long farmId, String identification, boolean active) {
        em.persist(FieldJpaEntity.builder().farmId(farmId).identification(identification).area(BigDecimal.TEN)
                .soilType("S").active(active).build());
    }

    @Test
    void countsOnlyActiveFields_groupedByFarm_andOmitsFarmsWithoutFields() {
        field(10L, "A1", true);
        field(10L, "A2", true);
        field(10L, "A3", false);
        field(20L, "B1", true);
        field(30L, "C1", false);
        em.flush();
        em.clear();

        assertThat(counts.countActiveByFarmIds(List.of(10L, 20L, 30L, 40L)))
                .containsOnly(entry(10L, 2), entry(20L, 1));
    }

    @Test
    void ignoresFarmsOutsideTheRequestedIds() {
        field(10L, "A1", true);
        field(20L, "B1", true);
        em.flush();
        em.clear();

        assertThat(counts.countActiveByFarmIds(List.of(20L))).containsOnlyKeys(20L);
    }

    @Test
    void emptyIds_returnEmptyMap() {
        assertThat(counts.countActiveByFarmIds(List.of())).isEmpty();
    }

    @Test
    void manyIds_areCountedInBatches_andRepeatedIdsDoNotDoubleTheCount() {
        field(5L, "F5", true);
        field(1_500L, "F1500a", true);
        field(1_500L, "F1500b", true);
        field(2_400L, "F2400", true);
        em.flush();
        em.clear();
        List<Long> ids = LongStream.rangeClosed(1, 2_500).boxed().collect(Collectors.toCollection(ArrayList::new));
        ids.add(1_500L);

        assertThat(counts.countActiveByFarmIds(ids)).containsOnly(entry(5L, 1), entry(1_500L, 2), entry(2_400L, 1));
    }
}
