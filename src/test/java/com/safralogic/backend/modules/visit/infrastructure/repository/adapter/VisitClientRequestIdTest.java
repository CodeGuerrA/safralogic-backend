package com.safralogic.backend.modules.visit.infrastructure.repository.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.mapper.AgriculturalLibraryPersistenceMapperImpl;
import com.safralogic.backend.shared.sync.DuplicateClientRequestException;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.infrastructure.repository.VisitRepository;
import com.safralogic.backend.modules.visit.infrastructure.repository.entity.VisitJpaEntity;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitDiagnosticItemPersistenceMapperImpl;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitPersistenceMapperImpl;

/**
 * Idempotência da criação (clientRequestId): a constraint única (usuário, clientRequestId)
 * barra a duplicata, a busca é sempre do usuário (IDOR) e visita sem o campo não colide.
 */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, VisitQueryAdapter.class, VisitPersistenceAdapter.class, VisitPersistenceMapperImpl.class,
        VisitDiagnosticItemPersistenceMapperImpl.class, AgriculturalLibraryPersistenceMapperImpl.class,
        IfMatchPrecondition.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED) // cada save() abre a própria transação, como em produção
class VisitClientRequestIdTest {

    private final UUID clientRequestId = UUID.randomUUID(); // novo por teste: a visita desativada do último teste não sai no deleteAll (@SQLRestriction)

    @Autowired private VisitQueryAdapter query;
    @Autowired private VisitPersistenceAdapter persistence;
    @Autowired private VisitRepository repository;

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    private Visit visit(String userId, UUID requestId) {
        return Visit.builder().fieldId(7L).cycleId(5L).title("Visita").date(LocalDate.of(2026, 3, 21))
                .startTime(LocalTime.NOON).userId(userId).status(VisitStatus.OPEN)
                .clientRequestId(requestId).build();
    }

    @Test
    void findsTheVisitOnlyForTheUserThatSentIt() {
        persistence.save(visit("ana", clientRequestId));

        assertThat(query.findByUserIdAndClientRequestId("ana", clientRequestId)).isPresent();
        assertThat(query.findByUserIdAndClientRequestId("bruno", clientRequestId)).isEmpty();
    }

    @Test
    void sameUserSameClientRequestId_isRejectedByTheConstraint() {
        persistence.save(visit("ana", clientRequestId));

        assertThatThrownBy(() -> persistence.save(visit("ana", clientRequestId)))
                .isInstanceOf(DuplicateClientRequestException.class);
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void otherUserMayUseTheSameUuid() {
        persistence.save(visit("ana", clientRequestId));
        persistence.save(visit("bruno", clientRequestId));

        assertThat(repository.count()).isEqualTo(2);
    }

    @Test
    void visitsWithoutClientRequestId_neverCollide() {
        persistence.save(visit("ana", null));
        persistence.save(visit("ana", null));

        assertThat(repository.count()).isEqualTo(2);
    }

    @Test
    void deactivatedVisit_isNotFound_butTheConstraintStillHoldsTheUuid() {
        Visit saved = persistence.save(visit("ana", clientRequestId));
        VisitJpaEntity entity = repository.findById(saved.getId()).orElseThrow();
        entity.setActive(false);
        repository.saveAndFlush(entity);

        assertThat(query.findByUserIdAndClientRequestId("ana", clientRequestId)).isEmpty();
        assertThatThrownBy(() -> persistence.save(visit("ana", clientRequestId)))
                .isInstanceOf(DuplicateClientRequestException.class);
    }
}
