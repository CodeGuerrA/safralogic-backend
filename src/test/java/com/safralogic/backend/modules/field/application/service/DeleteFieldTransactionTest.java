package com.safralogic.backend.modules.field.application.service;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.cycle.infrastructure.repository.adapter.CycleQueryAdapter;
import com.safralogic.backend.modules.cycle.infrastructure.repository.mapper.CyclePersistenceMapperImpl;
import com.safralogic.backend.modules.farm.infrastructure.repository.adapter.FarmQueryAdapter;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmDetailsMapperImpl;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmPersistenceMapperImpl;
import com.safralogic.backend.modules.field.application.event.FieldDeletedEvent;
import com.safralogic.backend.modules.field.infrastructure.repository.adapter.FieldPersistenceAdapter;
import com.safralogic.backend.modules.field.infrastructure.repository.adapter.FieldQueryAdapter;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldMapperDetailsImpl;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldPersistenceMapperImpl;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;
import com.safralogic.backend.shared.sync.SyncTestSupport;
import com.safralogic.backend.shared.sync.SyncTestSupport.Hierarchy;

/**
 * Excluir o talhão e a cascata (operações e safra) são uma coisa só: se um ouvinte do FieldDeletedEvent falha,
 * o talhão não pode ficar excluído com a safra ainda aberta. Os ouvintes rodam na thread de quem publica e
 * participam da transação dele (Spring Framework, "Standard and Custom Events").
 */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, DeleteFieldService.class, FieldQueryAdapter.class, FieldPersistenceAdapter.class, FarmQueryAdapter.class,
        FieldPersistenceMapperImpl.class, FieldMapperDetailsImpl.class, FarmPersistenceMapperImpl.class,
        FarmDetailsMapperImpl.class, IfMatchPrecondition.class, CycleQueryAdapter.class, CyclePersistenceMapperImpl.class, DeleteFieldTransactionTest.FailingCascade.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class DeleteFieldTransactionTest {

    @Autowired private DeleteFieldService service;
    @Autowired private FailingCascade cascade;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;
    @Autowired private JdbcTemplate jdbc;

    private Hierarchy ana;

    @BeforeEach
    void setup() {
        cascade.fail = false;
        ana = SyncTestSupport.persistHierarchy(em, tm, "ana");
    }

    private boolean fieldActive() {
        return jdbc.queryForObject("SELECT active FROM fields WHERE id = ?", Boolean.class, ana.fieldId());
    }

    @Test
    void execute_cascadeFails_talhaoContinuaAtivo() {
        cascade.fail = true;

        assertThatThrownBy(() -> service.execute(ana.fieldId(), "ana")).isInstanceOf(IllegalStateException.class);

        assertThat(fieldActive()).isTrue();
    }

    @Test
    void execute_cascadeSucceeds_talhaoFicaInativo() {
        service.execute(ana.fieldId(), "ana");

        assertThat(fieldActive()).isFalse();
    }

    /** Faz o papel de um ouvinte da cascata (como o que encerra a safra) que falha no meio. */
    @TestConfiguration
    static class FailingCascade {
        boolean fail;

        @EventListener
        void onFieldDeleted(FieldDeletedEvent event) {
            if (fail) {
                throw new IllegalStateException("falha simulada na cascata do talhão " + event.fieldId());
            }
        }
    }
}
