package com.safralogic.backend.modules;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.infrastructure.repository.adapter.CyclePersistenceAdapter;
import com.safralogic.backend.modules.cycle.infrastructure.repository.adapter.CycleQueryAdapter;
import com.safralogic.backend.modules.cycle.infrastructure.repository.mapper.CyclePersistenceMapperImpl;
import com.safralogic.backend.modules.farm.application.event.FarmDeletedEvent;
import com.safralogic.backend.modules.farm.application.exception.FarmBusinessException;
import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.application.listener.ProducerDeletedEventListener;
import com.safralogic.backend.modules.farm.application.service.DeactivateFarmsByProducerIdService;
import com.safralogic.backend.modules.farm.application.service.DeleteFarmService;
import com.safralogic.backend.modules.farm.infrastructure.repository.adapter.FarmPersistenceAdapter;
import com.safralogic.backend.modules.farm.infrastructure.repository.adapter.FarmQueryAdapter;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmDetailsMapperImpl;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmPersistenceMapperImpl;
import com.safralogic.backend.modules.field.application.event.FieldDeletedEvent;
import com.safralogic.backend.modules.field.application.exception.FieldBusinessException;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.application.listener.FarmDeletedEventListener;
import com.safralogic.backend.modules.field.application.service.DeactivateFieldsByFarmIdService;
import com.safralogic.backend.modules.field.application.service.DeleteFieldService;
import com.safralogic.backend.modules.field.infrastructure.repository.adapter.FieldPersistenceAdapter;
import com.safralogic.backend.modules.field.infrastructure.repository.adapter.FieldQueryAdapter;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldMapperDetailsImpl;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldPersistenceMapperImpl;
import com.safralogic.backend.modules.producer.application.exception.ProducerBusinessException;
import com.safralogic.backend.modules.producer.application.exception.ProducerNotFoundException;
import com.safralogic.backend.modules.producer.application.facade.ProducerModuleFacade;
import com.safralogic.backend.modules.producer.application.service.DeleteProducerService;
import com.safralogic.backend.modules.producer.infrastructure.repository.adapter.ProducerPersistenceAdapter;
import com.safralogic.backend.modules.producer.infrastructure.repository.adapter.ProducerQueryAdapter;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerMapperDetailsImpl;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerPersistenceMapperImpl;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;
import com.safralogic.backend.shared.sync.SyncTestSupport;
import com.safralogic.backend.shared.sync.SyncTestSupport.Hierarchy;

/**
 * Regra: talhão com safra em andamento não se exclui, nem direto, nem pela fazenda ou pelo produtor (senão a
 * regra seria contornada). Roda os serviços reais sobre o banco, com a cascata real de produtor para fazenda e
 * de fazenda para talhão, e prova que, recusada a exclusão, nada fica desativado e nenhum evento sai.
 */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, DeleteFieldService.class, DeleteFarmService.class, DeleteProducerService.class,
        DeactivateFieldsByFarmIdService.class, DeactivateFarmsByProducerIdService.class,
        FarmDeletedEventListener.class, ProducerDeletedEventListener.class,
        FieldQueryAdapter.class, FieldPersistenceAdapter.class, FarmQueryAdapter.class, FarmPersistenceAdapter.class,
        ProducerQueryAdapter.class, ProducerPersistenceAdapter.class, CycleQueryAdapter.class,
        CyclePersistenceAdapter.class, FieldPersistenceMapperImpl.class, FieldMapperDetailsImpl.class,
        FarmPersistenceMapperImpl.class, FarmDetailsMapperImpl.class, ProducerPersistenceMapperImpl.class,
        ProducerMapperDetailsImpl.class, CyclePersistenceMapperImpl.class, IfMatchPrecondition.class,
        DeleteBlockedByActiveCycleTest.EventRecorder.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class DeleteBlockedByActiveCycleTest {

    @Autowired private DeleteFieldService deleteField;
    @Autowired private DeleteFarmService deleteFarm;
    @Autowired private DeleteProducerService deleteProducer;
    @Autowired private CyclePersistenceAdapter cycles;
    @Autowired private EventRecorder events;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;
    @Autowired private JdbcTemplate jdbc;
    @MockitoBean private ProducerModuleFacade producerModuleFacade;

    private Hierarchy ana;
    private Hierarchy bruno;

    @BeforeEach
    void setup() {
        events.clear();
        ana = SyncTestSupport.persistHierarchy(em, tm, "ana");
        bruno = SyncTestSupport.persistHierarchy(em, tm, "bruno");
    }

    private void startCycle(Long fieldId, String owner, CycleStatus status) {
        cycles.save(Cycle.builder().fieldId(fieldId).name("Safra").culture("Soja")
                .startDate(LocalDate.of(2026, 10, 1)).status(status).createdBy(owner).build());
    }

    private boolean active(String table, Long id) {
        return jdbc.queryForObject("SELECT active FROM " + table + " WHERE id = ?", Boolean.class, id);
    }

    private void assertNothingDeactivated(Hierarchy owner) {
        assertThat(active("fields", owner.fieldId())).isTrue();
        assertThat(active("farms", owner.farmId())).isTrue();
        assertThat(active("producers", owner.producerId())).isTrue();
        assertThat(events.fieldDeletions).isEmpty();
        assertThat(events.farmDeletions).isEmpty();
    }

    @Test
    void deleteField_activeCycle_lancaConflitoENadaMuda() {
        startCycle(ana.fieldId(), "ana", CycleStatus.ACTIVE);

        assertThatThrownBy(() -> deleteField.execute(ana.fieldId(), "ana"))
                .isInstanceOfSatisfying(FieldBusinessException.class,
                        e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT));

        assertNothingDeactivated(ana);
    }

    @Test
    void deleteField_completedCycle_exclui() {
        startCycle(ana.fieldId(), "ana", CycleStatus.COMPLETED);

        deleteField.execute(ana.fieldId(), "ana");

        assertThat(active("fields", ana.fieldId())).isFalse();
    }

    @Test
    void deleteField_noCycle_exclui() {
        deleteField.execute(ana.fieldId(), "ana");

        assertThat(active("fields", ana.fieldId())).isFalse();
        assertThat(events.fieldDeletions).containsExactly(ana.fieldId());
    }

    @Test
    void deleteField_activeCycleOfAnotherAccount_lancaNaoEncontradoENaoConflito() {
        startCycle(ana.fieldId(), "ana", CycleStatus.ACTIVE);

        assertThatThrownBy(() -> deleteField.execute(ana.fieldId(), "bruno"))
                .isInstanceOf(FieldNotFoundException.class);

        assertNothingDeactivated(ana);
    }

    @Test
    void deleteFarm_fieldWithActiveCycle_lancaConflitoENadaMuda() {
        startCycle(ana.fieldId(), "ana", CycleStatus.ACTIVE);

        assertThatThrownBy(() -> deleteFarm.execute(ana.farmId(), "ana"))
                .isInstanceOfSatisfying(FarmBusinessException.class,
                        e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT));

        assertNothingDeactivated(ana);
    }

    @Test
    void deleteFarm_noActiveCycle_excluiFazendaETalhoes() {
        startCycle(ana.fieldId(), "ana", CycleStatus.COMPLETED);

        deleteFarm.execute(ana.farmId(), "ana");

        assertThat(active("farms", ana.farmId())).isFalse();
        assertThat(active("fields", ana.fieldId())).isFalse();
    }

    @Test
    void deleteFarm_activeCycleOfAnotherAccount_lancaNaoEncontradoENaoConflito() {
        startCycle(ana.fieldId(), "ana", CycleStatus.ACTIVE);

        assertThatThrownBy(() -> deleteFarm.execute(ana.farmId(), "bruno"))
                .isInstanceOf(FarmNotFoundException.class);

        assertNothingDeactivated(ana);
    }

    @Test
    void deleteProducer_fieldWithActiveCycle_lancaConflitoENadaMuda() {
        startCycle(ana.fieldId(), "ana", CycleStatus.ACTIVE);

        assertThatThrownBy(() -> deleteProducer.execute(ana.producerId(), "ana"))
                .isInstanceOfSatisfying(ProducerBusinessException.class,
                        e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT));

        assertNothingDeactivated(ana);
    }

    @Test
    void deleteProducer_activeCycleOnlyInAnotherProducer_exclui() {
        startCycle(bruno.fieldId(), "bruno", CycleStatus.ACTIVE);

        deleteProducer.execute(ana.producerId(), "ana");

        assertThat(active("producers", ana.producerId())).isFalse();
        assertThat(active("fields", bruno.fieldId())).isTrue();
    }

    @Test
    void deleteProducer_noActiveCycle_excluiProdutorFazendasETalhoes() {
        deleteProducer.execute(ana.producerId(), "ana");

        assertThat(active("producers", ana.producerId())).isFalse();
        assertThat(active("farms", ana.farmId())).isFalse();
        assertThat(active("fields", ana.fieldId())).isFalse();
    }

    @Test
    void deleteProducer_activeCycleOfAnotherAccount_lancaNaoEncontradoENaoConflito() {
        startCycle(ana.fieldId(), "ana", CycleStatus.ACTIVE);

        assertThatThrownBy(() -> deleteProducer.execute(ana.producerId(), "bruno"))
                .isInstanceOf(ProducerNotFoundException.class);

        assertNothingDeactivated(ana);
    }

    /** Anota os eventos de cascata que saíram: recusada a exclusão, nenhum pode ter saído. */
    @TestConfiguration
    static class EventRecorder {
        final List<Long> fieldDeletions = new ArrayList<>();
        final List<Long> farmDeletions = new ArrayList<>();

        void clear() {
            fieldDeletions.clear();
            farmDeletions.clear();
        }

        @EventListener
        void on(FieldDeletedEvent event) {
            fieldDeletions.add(event.fieldId());
        }

        @EventListener
        void on(FarmDeletedEvent event) {
            farmDeletions.add(event.farmId());
        }
    }
}
