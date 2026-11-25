package com.safralogic.backend.modules.cycle.infrastructure.repository.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.UUID;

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
 * Ids das safras do dono (o do talhão) que casam com o texto, a busca dos relatórios: sem diferenciar
 * maiúsculas nem acentos, curinga do LIKE vale como letra, e safra de outra pessoa nunca entra.
 */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, CyclePersistenceAdapter.class, CycleQueryAdapter.class, CyclePersistenceMapperImpl.class })
class CycleIdSearchTest {

    @Autowired private CyclePersistenceAdapter persistence;
    @Autowired private CycleQueryAdapter query;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;

    /** O apoio grava em transação própria (confirmada): dono novo por teste, para um não ver o dado do outro. */
    private static String newOwner(String prefix) {
        return prefix + "-" + UUID.randomUUID();
    }

    private Long cycle(Hierarchy owner, String name, String createdBy) {
        Long id = persistence.save(Cycle.builder().fieldId(owner.fieldId()).name(name).culture("Soja")
                .startDate(LocalDate.of(2025, 10, 1)).status(CycleStatus.COMPLETED).createdBy(createdBy).build())
                .getId();
        em.flush();
        return id;
    }

    @Test
    void findIdsByOwnerAndName_termWithoutAccent_ignoraCaixaEAcento() {
        String owner = newOwner("ana");
        Hierarchy ana = SyncTestSupport.persistHierarchy(em, tm, owner);
        Long id = cycle(ana, "Safra Açaí 2025/26", owner);

        assertThat(query.findIdsByOwnerAndName(owner, "acai")).containsExactly(id);
        assertThat(query.findIdsByOwnerAndName(owner, "SAFRA AÇAÍ 2025/26")).containsExactly(id);
    }

    @Test
    void findIdsByOwnerAndName_sameNameOfAnotherOwner_naoEntra() {
        String anaOwner = newOwner("ana");
        String brunoOwner = newOwner("bruno");
        Long anaCycle = cycle(SyncTestSupport.persistHierarchy(em, tm, anaOwner), "Safra 2025/26", anaOwner);
        Long brunoCycle = cycle(SyncTestSupport.persistHierarchy(em, tm, brunoOwner), "Safra 2025/26", brunoOwner);

        assertThat(query.findIdsByOwnerAndName(anaOwner, "safra")).containsExactly(anaCycle);
        assertThat(query.findIdsByOwnerAndName(brunoOwner, "safra")).containsExactly(brunoCycle);
    }

    @Test
    void findIdsByOwnerAndName_percentOrUnderscore_valeComoLetra() {
        String owner = newOwner("ana");
        cycle(SyncTestSupport.persistHierarchy(em, tm, owner), "Safra 2025/26", owner);

        assertThat(query.findIdsByOwnerAndName(owner, "%")).isEmpty();
        assertThat(query.findIdsByOwnerAndName(owner, "_")).isEmpty();
        assertThat(query.findIdsByOwnerAndName(owner, "' OR 1=1 --")).isEmpty();
    }
}
