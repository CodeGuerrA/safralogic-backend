package com.safralogic.backend.modules.operation.infrastructure.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.TimeZone;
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
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.infrastructure.repository.OperationRepository;
import com.safralogic.backend.modules.operation.infrastructure.repository.entity.OperationJpaEntity;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationAIMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationDetailsMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapperImpl;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;
import com.safralogic.backend.shared.util.BrazilDateTime;

/**
 * A operação passa a guardar quando foi criada e alterada (o feed de sincronização do app ordena por
 * COALESCE(updated_at, created_at)), e a resposta da API traz as duas datas.
 */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, com.safralogic.backend.shared.sync.IfMatchPrecondition.class, OperationPersistenceAdapter.class, OperationQueryAdapter.class, OperationPersistenceMapperImpl.class,
        OperationDetailsMapperImpl.class, OperationAIMapperImpl.class, OperationApiMapperImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class OperationTimestampsTest {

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
                    .producerId(producer.getId()).userId("ana").active(true).build());
            fieldId = em.persistAndFlush(FieldJpaEntity.builder().farmId(farm.getId()).identification("A1")
                    .area(BigDecimal.TEN).soilType("S").active(true).build()).getId();
        });
    }

    private Operation newOperation() {
        return Operation.builder().fieldId(fieldId).type(OperationType.PLANTING).date(LocalDate.of(2026, 3, 21))
                .time(LocalTime.NOON).area(BigDecimal.ONE).createdBy("ana").build();
    }

    @Test
    void creating_setsCreatedAt_andLeavesUpdatedAtEmpty() {
        Operation saved = persistence.save(newOperation());

        OperationJpaEntity row = repository.findById(saved.getId()).orElseThrow();
        assertThat(row.getCreatedAt()).isNotNull();
        assertThat(row.getUpdatedAt()).isNull();
    }

    @Test
    void changingAnOperation_setsUpdatedAt_andKeepsCreatedAt() {
        Operation created = persistence.save(newOperation());
        var createdAt = repository.findById(created.getId()).orElseThrow().getCreatedAt();

        Operation loaded = new OperationPersistenceMapperImpl()
                .toDomain(repository.findById(created.getId()).orElseThrow());
        loaded.reschedule(LocalDate.of(2026, 4, 2), LocalTime.of(8, 0));
        persistence.save(loaded);

        OperationJpaEntity row = repository.findById(created.getId()).orElseThrow();
        assertThat(row.getUpdatedAt()).isNotNull();
        assertThat(row.getCreatedAt()).isEqualTo(createdAt);
    }

    @Test
    void createdAtFollowsTheBrazilianClockEvenWhenTheJvmRunsInUtc() {
        TimeZone original = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        try {
            Operation saved = persistence.save(newOperation());

            LocalDateTime createdAt = repository.findById(saved.getId()).orElseThrow().getCreatedAt();
            // se gravasse no fuso da JVM (UTC), a janela de 5 min do feed (relógio de Brasília) esconderia a linha por 3 h
            assertThat(Duration.between(createdAt, LocalDateTime.now(BrazilDateTime.ZONE)).abs())
                    .isLessThan(Duration.ofMinutes(2));
        } finally {
            TimeZone.setDefault(original);
        }
    }

    @Test
    void theResponseCarriesBothDates() {
        Operation created = persistence.save(newOperation());
        Operation loaded = new OperationPersistenceMapperImpl()
                .toDomain(repository.findById(created.getId()).orElseThrow());

        OperationResponse response = apiMapper.toResponse(loaded);

        assertThat(response.createdAt()).isNotNull();
        assertThat(response.updatedAt()).isNull();
    }

    @Test
    void completionNotes_roundTripThroughTheDatabaseAndTheResponse() {
        Operation saved = persistence.save(newOperation());
        saved.complete("Aplicado em todo o talhão");
        Operation updated = persistence.update(saved);

        assertThat(updated.getCompletionNotes()).isEqualTo("Aplicado em todo o talhão");
        assertThat(apiMapper.toResponse(updated).completionNotes()).isEqualTo("Aplicado em todo o talhão");

        updated.reopen();
        Operation reopened = persistence.update(updated);
        assertThat(reopened.getCompletionNotes()).isEqualTo("Aplicado em todo o talhão");
    }
}
