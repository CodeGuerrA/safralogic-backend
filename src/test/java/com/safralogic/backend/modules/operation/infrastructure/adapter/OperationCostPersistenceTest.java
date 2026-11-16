package com.safralogic.backend.modules.operation.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.operation.api.dto.response.OperationResponse;
import com.safralogic.backend.modules.operation.api.mapper.OperationApiMapperImpl;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.infrastructure.repository.OperationRepository;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationAIMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationDetailsMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapperImpl;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;

/**
 * O custo da operação (R$, valor da nota fiscal) é gravado, lido de volta e devolvido na resposta da API,
 * que é a mesma do feed de sincronização do app.
 */
@DataJpaTest
@Import({ com.safralogic.backend.shared.sync.IfMatchPrecondition.class, OperationPersistenceAdapter.class, OperationQueryAdapter.class, OperationPersistenceMapperImpl.class,
        OperationDetailsMapperImpl.class, OperationAIMapperImpl.class, OperationApiMapperImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class OperationCostPersistenceTest {

    @Autowired private OperationPersistenceAdapter persistence;
    @Autowired private OperationRepository repository;
    @Autowired private OperationApiMapperImpl apiMapper;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager transactionManager;

    private Long fieldId;

    @BeforeEach
    void setup() {
        repository.deleteAll();
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            ProducerJpaEntity producer = ProducerFixture.validJpaEntity();
            producer.setId(null);
            producer.setUserId("ana");
            producer.setEmail(UUID.randomUUID() + "@teste.com");
            producer.setDocument("doc-" + UUID.randomUUID());
            producer = em.persistAndFlush(producer);
            FarmJpaEntity farm = em.persistAndFlush(FarmJpaEntity.builder().name("Fazenda").city("C").state("ST")
                    .producer(producer).userId("ana").active(true).build());
            fieldId = em.persistAndFlush(FieldJpaEntity.builder().farm(farm).identification("A1")
                    .area(BigDecimal.TEN).soilType("S").active(true).build()).getId();
        });
    }

    private Operation operation(Long cycleId, BigDecimal cost) {
        return Operation.builder().fieldId(fieldId).cycleId(cycleId).type(OperationType.SPRAYING)
                .date(LocalDate.of(2026, 3, 21)).time(LocalTime.NOON).area(BigDecimal.ONE).createdBy("ana")
                .cost(cost).build();
    }

    @Test
    void theCostIsStoredAndReturnedInTheResponse() {
        Operation created = persistence.save(operation(7L, new BigDecimal("1533.95")));

        Operation loaded = new OperationPersistenceMapperImpl()
                .toDomain(repository.findById(created.getId()).orElseThrow());
        OperationResponse response = apiMapper.toResponse(loaded);

        assertThat(loaded.getCost()).isEqualByComparingTo("1533.95");
        assertThat(response.cost()).isEqualByComparingTo("1533.95");
    }

    @Test
    void anOperationWithoutCostKeepsItEmpty() {
        Operation created = persistence.save(operation(7L, null));

        assertThat(repository.findById(created.getId()).orElseThrow().getCost()).isNull();
    }
}
