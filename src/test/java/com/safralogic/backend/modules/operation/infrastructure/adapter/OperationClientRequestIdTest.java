package com.safralogic.backend.modules.operation.infrastructure.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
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
import com.safralogic.backend.shared.sync.DuplicateClientRequestException;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.infrastructure.repository.OperationRepository;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationAIMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationDetailsMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapperImpl;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;

/**
 * Idempotência da criação (clientRequestId): a constraint única (usuário, clientRequestId) barra a
 * duplicata, a busca é sempre do usuário que enviou (IDOR) e operação sem o campo (web) não colide.
 */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, com.safralogic.backend.shared.sync.IfMatchPrecondition.class, OperationPersistenceAdapter.class, OperationQueryAdapter.class, OperationPersistenceMapperImpl.class,
        OperationDetailsMapperImpl.class, OperationAIMapperImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED) // cada save() abre a própria transação, como em produção
class OperationClientRequestIdTest {

    private final UUID clientRequestId = UUID.randomUUID();

    @Autowired private OperationPersistenceAdapter persistence;
    @Autowired private OperationQueryAdapter query;
    @Autowired private OperationRepository repository;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager transactionManager;

    private Long fieldId;

    @BeforeEach
    void setup() {
        repository.deleteAll();
        // O teste roda sem transação (cada save() abre a sua); só o cenário de talhão precisa de uma.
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

    private Operation operation(String createdBy, UUID requestId) {
        return Operation.builder().fieldId(fieldId).type(OperationType.PLANTING).date(LocalDate.of(2026, 3, 21))
                .time(LocalTime.NOON).area(BigDecimal.ONE).createdBy(createdBy).clientRequestId(requestId).build();
    }

    @Test
    void findsTheOperationOnlyForTheUserThatSentIt() {
        persistence.save(operation("ana", clientRequestId));

        assertThat(query.findByCreatorAndClientRequestId("ana", clientRequestId)).isPresent();
        assertThat(query.findByCreatorAndClientRequestId("bruno", clientRequestId)).isEmpty();
    }

    @Test
    void sameUserSameClientRequestId_isRejectedByTheConstraint() {
        persistence.save(operation("ana", clientRequestId));

        assertThatThrownBy(() -> persistence.save(operation("ana", clientRequestId)))
                .isInstanceOf(DuplicateClientRequestException.class);
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void otherUserMayUseTheSameUuid() {
        persistence.save(operation("ana", clientRequestId));
        persistence.save(operation("bruno", clientRequestId));

        assertThat(repository.count()).isEqualTo(2);
    }

    @Test
    void operationsWithoutClientRequestId_neverCollide() {
        persistence.save(operation("ana", null));
        persistence.save(operation("ana", null));

        assertThat(repository.count()).isEqualTo(2);
    }
}
