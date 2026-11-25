package com.safralogic.backend.modules.operation.infrastructure.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.operation.api.dto.response.OperationResponse;
import com.safralogic.backend.modules.operation.api.mapper.OperationApiMapperImpl;
import com.safralogic.backend.modules.operation.domain.dto.response.CycleCostSummary;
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
@Import({ CrossModulePortsTestConfig.class, com.safralogic.backend.shared.sync.IfMatchPrecondition.class, OperationPersistenceAdapter.class, OperationQueryAdapter.class, OperationCostQueryAdapter.class, OperationPersistenceMapperImpl.class,
        OperationDetailsMapperImpl.class, OperationAIMapperImpl.class, OperationApiMapperImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class OperationCostPersistenceTest {

    @Autowired private OperationPersistenceAdapter persistence;
    @Autowired private OperationCostQueryAdapter costs;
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
                    .producerId(producer.getId()).userId("ana").active(true).build());
            fieldId = em.persistAndFlush(FieldJpaEntity.builder().farmId(farm.getId()).identification("A1")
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

    private Map<Long, CycleCostSummary> summariesOf(List<Long> cycleIds) {
        return costs.summarizeByCycle(cycleIds, List.of()).stream()
                .collect(Collectors.toMap(CycleCostSummary::cycleId, Function.identity()));
    }

    @Test
    void sumsTheCostOfEachCycleAndCountsTheOperationsWithoutCost() {
        persistence.save(operation(7L, new BigDecimal("1000.00")));
        persistence.save(operation(7L, new BigDecimal("533.95")));
        persistence.save(operation(7L, null));
        persistence.save(operation(8L, new BigDecimal("10.00")));
        persistence.save(operation(9L, new BigDecimal("999.00"))); // outra safra, fora do pedido

        Map<Long, CycleCostSummary> byCycle = summariesOf(List.of(7L, 8L));

        assertThat(byCycle).containsOnlyKeys(7L, 8L);
        assertThat(byCycle.get(7L).totalCost()).isEqualByComparingTo("1533.95");
        assertThat(byCycle.get(7L).operationCount()).isEqualTo(3);
        assertThat(byCycle.get(7L).operationsWithoutCost()).isEqualTo(1);
        assertThat(byCycle.get(8L).totalCost()).isEqualByComparingTo("10.00");
        assertThat(byCycle.get(8L).operationsWithoutCost()).isZero();
    }

    @Test
    void aCycleWhoseOperationsHaveNoCostHasNoTotal() {
        persistence.save(operation(7L, null));

        CycleCostSummary summary = summariesOf(List.of(7L)).get(7L);

        assertThat(summary.totalCost()).isNull();
        assertThat(summary.operationsWithoutCost()).isEqualTo(1);
    }

    @Test
    void aDeletedOperationDoesNotCount() {
        persistence.save(operation(7L, new BigDecimal("100.00")));
        Operation deleted = persistence.save(operation(7L, new BigDecimal("900.00")));
        Operation loaded = new OperationPersistenceMapperImpl()
                .toDomain(repository.findById(deleted.getId()).orElseThrow());
        loaded.deactivate(LocalDateTime.now());
        persistence.save(loaded);

        assertThat(summariesOf(List.of(7L)).get(7L).totalCost()).isEqualByComparingTo("100.00");
    }

    @Test
    void noCyclesAsked_noQueryAndNoSummary() {
        assertThat(costs.summarizeByCycle(List.of(), List.of())).isEmpty();
    }

    @Test
    void anOperationCoveredByStockCost_doesNotCountAsWithoutCost() {
        Operation withStock = persistence.save(operation(7L, null));
        persistence.save(operation(7L, null));
        persistence.save(operation(7L, new BigDecimal("10.00")));

        CycleCostSummary summary = costs.summarizeByCycle(List.of(7L), List.of(withStock.getId())).get(0);

        assertThat(summary.operationCount()).isEqualTo(3);
        assertThat(summary.operationsWithoutCost()).isEqualTo(1);
    }
}
