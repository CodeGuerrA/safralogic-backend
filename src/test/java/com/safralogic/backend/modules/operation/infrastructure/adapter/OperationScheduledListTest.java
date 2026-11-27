package com.safralogic.backend.modules.operation.infrastructure.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.operation.domain.dto.response.OperationResponseDetails;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.infrastructure.repository.OperationRepository;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationAIMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationDetailsMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapperImpl;
import com.safralogic.backend.shared.sync.SyncTestSupport;
import com.safralogic.backend.shared.sync.SyncTestSupport.Hierarchy;

/** "Agendadas" é a agenda: todas as pendentes do usuário (as atrasadas primeiro) e nenhuma concluída. */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, com.safralogic.backend.shared.sync.IfMatchPrecondition.class, OperationPersistenceAdapter.class,
        OperationQueryAdapter.class, OperationPersistenceMapperImpl.class, OperationDetailsMapperImpl.class,
        OperationAIMapperImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class OperationScheduledListTest {

    @Autowired private OperationPersistenceAdapter persistence;
    @Autowired private OperationQueryAdapter query;
    @Autowired private OperationRepository repository;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;

    private Hierarchy ana;

    @BeforeEach
    void setup() {
        repository.deleteAll();
        ana = SyncTestSupport.persistHierarchy(em, tm, "ana");
    }

    private void save(LocalDate date, OperationStatus status) {
        persistence.save(Operation.builder().fieldId(ana.fieldId()).type(OperationType.PLANTING).date(date)
                .time(LocalTime.NOON).area(BigDecimal.ONE).status(status).createdBy("ana").build());
    }

    @Test
    void listScheduledDetailsByUserId_overduePending_appearsFirstInDateOrder() {
        LocalDate today = LocalDate.now();
        save(today.plusDays(3), OperationStatus.PENDING);
        save(today.minusDays(1), OperationStatus.PENDING);
        save(today.plusDays(1), OperationStatus.COMPLETED);
        save(today, OperationStatus.PENDING);

        List<OperationResponseDetails> scheduled = query.listScheduledDetailsByUserId("ana");

        assertThat(scheduled).extracting(OperationResponseDetails::date)
                .containsExactly(today.minusDays(1), today, today.plusDays(3));
    }

    @Test
    void listScheduledDetailsByUserId_completedOverdueOperation_staysOut() {
        save(LocalDate.now().minusDays(2), OperationStatus.COMPLETED);

        assertThat(query.listScheduledDetailsByUserId("ana")).isEmpty();
    }

    @Test
    void eachScheduledOperation_carriesItsTimeAndSituation() {
        save(LocalDate.now(), OperationStatus.PENDING);

        List<OperationResponseDetails> scheduled = query.listScheduledDetailsByUserId("ana");

        assertThat(scheduled).singleElement().satisfies(details -> {
            assertThat(details.time()).isEqualTo(LocalTime.NOON);
            assertThat(details.status()).isEqualTo("Pendente");
        });
    }
}
