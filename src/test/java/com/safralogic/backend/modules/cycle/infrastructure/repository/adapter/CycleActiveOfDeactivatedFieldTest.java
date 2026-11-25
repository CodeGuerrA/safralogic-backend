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

/**
 * A cascata do FieldDeletedEvent roda com o talhão JÁ desativado: a busca da safra ativa
 * não pode aplicar a restrição de talhão ativo (nada de junção com o talhão).
 */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, CyclePersistenceAdapter.class, CycleQueryAdapter.class, CyclePersistenceMapperImpl.class })
class CycleActiveOfDeactivatedFieldTest {

    @Autowired private CyclePersistenceAdapter persistence;
    @Autowired private CycleQueryAdapter query;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;

    @Test
    void should_findActiveCycleAndComplete_when_fieldAlreadyDeactivated() {
        Hierarchy ana = SyncTestSupport.persistHierarchy(em, tm, "ana");
        Cycle created = persistence.save(Cycle.builder().fieldId(ana.fieldId()).name("Safra").culture("Soja")
                .startDate(LocalDate.of(2026, 10, 1)).status(CycleStatus.ACTIVE).createdBy("ana").build());
        em.flush();
        em.getEntityManager().createNativeQuery("UPDATE fields SET active = false WHERE id = :id")
                .setParameter("id", ana.fieldId()).executeUpdate();
        em.clear();

        Cycle found = query.findActiveByFieldId(ana.fieldId()).orElseThrow();
        found.complete(LocalDate.of(2026, 11, 9));
        persistence.save(found);
        em.flush();
        em.clear();

        assertThat(found.getId()).isEqualTo(created.getId());
        assertThat(query.findActiveByFieldId(ana.fieldId())).isEmpty();
        assertThat(query.findById(created.getId()).orElseThrow().getStatus()).isEqualTo(CycleStatus.COMPLETED);
    }
}
