package com.safralogic.backend.shared.sync;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.mapper.AgriculturalLibraryPersistenceMapperImpl;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.infrastructure.repository.adapter.FarmPersistenceAdapter;
import com.safralogic.backend.modules.farm.infrastructure.repository.adapter.FarmQueryAdapter;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmDetailsMapperImpl;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmPersistenceMapperImpl;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.infrastructure.repository.adapter.FieldPersistenceAdapter;
import com.safralogic.backend.modules.field.infrastructure.repository.adapter.FieldQueryAdapter;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldMapperDetailsImpl;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldPersistenceMapperImpl;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.infrastructure.adapter.OperationPersistenceAdapter;
import com.safralogic.backend.modules.operation.infrastructure.adapter.OperationQueryAdapter;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationAIMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationDetailsMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapperImpl;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.infrastructure.repository.adapter.ProducerPersistenceAdapter;
import com.safralogic.backend.modules.producer.infrastructure.repository.adapter.ProducerQueryAdapter;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerMapperDetailsImpl;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerPersistenceMapperImpl;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.infrastructure.repository.adapter.VisitPersistenceAdapter;
import com.safralogic.backend.modules.visit.infrastructure.repository.adapter.VisitQueryAdapter;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitDiagnosticItemPersistenceMapperImpl;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitPersistenceMapperImpl;
import com.safralogic.backend.shared.sync.SyncTestSupport.Hierarchy;

/**
 * Edição contra exclusão: dois usuários (ou dois aparelhos) leem o mesmo registro, um exclui e o outro grava o
 * objeto que leu. O serviço lê, altera e grava o objeto inteiro, então o registro excluído não pode voltar nem
 * a gravação virar erro de servidor: o adapter deixa subir a falha de gravação sem embrulhá-la em
 * {@code *BusinessException} (que seria 500), e o tratador global a responde como "não encontrado" (ver
 * {@code PersistenceExceptionHandlerRecordGoneTest}). A corrida é montada em ordem fixa: duas leituras, a
 * exclusão, a gravação. Sem threads nem espera.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:edit-vs-delete;DB_CLOSE_DELAY=-1;"
        + "INIT=RUNSCRIPT FROM 'classpath:h2-init.sql'")
@Import({ CrossModulePortsTestConfig.class, IfMatchPrecondition.class,
        ProducerPersistenceAdapter.class, ProducerQueryAdapter.class, ProducerPersistenceMapperImpl.class,
        ProducerMapperDetailsImpl.class,
        FarmPersistenceAdapter.class, FarmQueryAdapter.class, FarmPersistenceMapperImpl.class,
        FarmDetailsMapperImpl.class,
        FieldPersistenceAdapter.class, FieldQueryAdapter.class, FieldPersistenceMapperImpl.class,
        FieldMapperDetailsImpl.class,
        OperationPersistenceAdapter.class, OperationQueryAdapter.class, OperationPersistenceMapperImpl.class,
        OperationDetailsMapperImpl.class, OperationAIMapperImpl.class,
        VisitPersistenceAdapter.class, VisitQueryAdapter.class, VisitPersistenceMapperImpl.class,
        VisitDiagnosticItemPersistenceMapperImpl.class, AgriculturalLibraryPersistenceMapperImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class EditAgainstDeleteTest {

    @Autowired private ProducerPersistenceAdapter producers;
    @Autowired private ProducerQueryAdapter producerQuery;
    @Autowired private FarmPersistenceAdapter farms;
    @Autowired private FarmQueryAdapter farmQuery;
    @Autowired private FieldPersistenceAdapter fields;
    @Autowired private FieldQueryAdapter fieldQuery;
    @Autowired private OperationPersistenceAdapter operations;
    @Autowired private OperationQueryAdapter operationQuery;
    @Autowired private VisitPersistenceAdapter visits;
    @Autowired private VisitQueryAdapter visitQuery;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;

    private Hierarchy ana;

    @BeforeEach
    void setup() {
        ana = SyncTestSupport.persistHierarchy(em, tm, "ana");
    }

    @Test
    void producer_editAfterTheOtherOneDeleted_isNotAServerError() {
        Producer mine = producerQuery.findById(ana.producerId(), "ana").orElseThrow();
        Producer theOther = producerQuery.findById(ana.producerId(), "ana").orElseThrow();
        theOther.deactivate();
        producers.save(theOther);

        assertThatThrownBy(() -> producers.update(mine)).isInstanceOf(ObjectOptimisticLockingFailureException.class);
        assertThat(producerQuery.findById(ana.producerId(), "ana")).isEmpty(); // continua excluído
    }

    @Test
    void farm_editAfterTheOtherOneDeleted_isNotAServerError() {
        Farm mine = farmQuery.findById(ana.farmId(), "ana").orElseThrow();
        Farm theOther = farmQuery.findById(ana.farmId(), "ana").orElseThrow();
        theOther.deactivate();
        farms.save(theOther);

        assertThatThrownBy(() -> farms.update(mine)).isInstanceOf(ObjectOptimisticLockingFailureException.class);
        assertThat(farmQuery.findById(ana.farmId(), "ana")).isEmpty();
    }

    @Test
    void field_editAfterTheOtherOneDeleted_isNotAServerError() {
        Field mine = fieldQuery.findById(ana.fieldId()).orElseThrow();
        Field theOther = fieldQuery.findById(ana.fieldId()).orElseThrow();
        theOther.deactivate();
        fields.save(theOther);

        assertThatThrownBy(() -> fields.update(mine)).isInstanceOf(ObjectOptimisticLockingFailureException.class);
        assertThat(fieldQuery.findById(ana.fieldId())).isEmpty();
    }

    @Test
    void operation_editAfterTheOtherOneDeleted_isNotAServerError() {
        Operation saved = operations.save(Operation.builder().fieldId(ana.fieldId()).type(OperationType.PLANTING)
                .date(LocalDate.of(2026, 3, 21)).time(LocalTime.NOON).area(BigDecimal.ONE).createdBy("ana").build());
        Operation mine = operationQuery.findByIdAndUserId(saved.getId(), "ana").orElseThrow();
        Operation theOther = operationQuery.findByIdAndUserId(saved.getId(), "ana").orElseThrow();
        theOther.deactivate(LocalDateTime.now());
        operations.save(theOther);
        mine.reschedule(LocalDate.of(2026, 4, 1), LocalTime.NOON);

        assertThatThrownBy(() -> operations.update(mine)).isInstanceOf(ObjectOptimisticLockingFailureException.class);
        assertThat(operationQuery.findByIdAndUserId(saved.getId(), "ana")).isEmpty();
    }

    @Test
    void visit_editAfterTheOtherOneDeleted_isNotAServerError() {
        Visit saved = visits.save(Visit.builder().fieldId(ana.fieldId()).cycleId(5L).userId("ana").title("Visita")
                .date(LocalDate.of(2026, 3, 21)).startTime(LocalTime.NOON).build());
        Visit mine = visitQuery.findById(saved.getId()).orElseThrow();
        Visit theOther = visitQuery.findById(saved.getId()).orElseThrow();
        theOther.deactivate(LocalDateTime.now());
        visits.save(theOther);
        mine.update("Outro título", null, null, null);

        assertThatThrownBy(() -> visits.save(mine)).isInstanceOf(ObjectOptimisticLockingFailureException.class);
        assertThat(visitQuery.findById(saved.getId())).isEmpty();
    }
}
