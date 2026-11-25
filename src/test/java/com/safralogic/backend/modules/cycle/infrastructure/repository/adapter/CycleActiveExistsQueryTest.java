package com.safralogic.backend.modules.cycle.infrastructure.repository.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.infrastructure.repository.mapper.CyclePersistenceMapperImpl;
import com.safralogic.backend.shared.sync.SyncTestSupport;
import com.safralogic.backend.shared.sync.SyncTestSupport.Hierarchy;

/** "Tem safra em andamento?" por talhão, por fazenda e por produtor: só ACTIVE conta, e só dentro do alvo. */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, CyclePersistenceAdapter.class, CycleQueryAdapter.class, CyclePersistenceMapperImpl.class })
class CycleActiveExistsQueryTest {

    @Autowired private CyclePersistenceAdapter persistence;
    @Autowired private CycleQueryAdapter query;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;

    private void cycle(Long fieldId, CycleStatus status) {
        persistence.save(Cycle.builder().fieldId(fieldId).name("Safra").culture("Soja")
                .startDate(LocalDate.of(2026, 10, 1)).status(status).createdBy("ana").build());
        em.flush();
    }

    @Test
    void existsActive_activeCycle_trueAtFieldFarmAndProducerLevel() {
        Hierarchy ana = SyncTestSupport.persistHierarchy(em, tm, "ana");
        cycle(ana.fieldId(), CycleStatus.ACTIVE);

        assertThat(query.existsActiveByFieldId(ana.fieldId())).isTrue();
        assertThat(query.existsActiveByFarmId(ana.farmId())).isTrue();
        assertThat(query.existsActiveByProducerId(ana.producerId())).isTrue();
    }

    @Test
    void existsActive_onlyCompletedCycle_false() {
        Hierarchy ana = SyncTestSupport.persistHierarchy(em, tm, "ana");
        cycle(ana.fieldId(), CycleStatus.COMPLETED);

        assertThat(query.existsActiveByFieldId(ana.fieldId())).isFalse();
        assertThat(query.existsActiveByFarmId(ana.farmId())).isFalse();
        assertThat(query.existsActiveByProducerId(ana.producerId())).isFalse();
    }

    @Test
    void existsActive_cycleOfAnotherHierarchy_false() {
        Hierarchy ana = SyncTestSupport.persistHierarchy(em, tm, "ana");
        Hierarchy bruno = SyncTestSupport.persistHierarchy(em, tm, "bruno");
        cycle(bruno.fieldId(), CycleStatus.ACTIVE);

        assertThat(query.existsActiveByFieldId(ana.fieldId())).isFalse();
        assertThat(query.existsActiveByFarmId(ana.farmId())).isFalse();
        assertThat(query.existsActiveByProducerId(ana.producerId())).isFalse();
    }
}
