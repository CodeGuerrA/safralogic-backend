package com.safralogic.backend.modules.cycle.infrastructure.repository.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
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

import com.safralogic.backend.modules.cycle.application.service.CreateCycleService;
import com.safralogic.backend.modules.cycle.domain.service.GenerateCycleName;
import com.safralogic.backend.modules.cycle.domain.dto.CreateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.infrastructure.repository.CycleRepository;
import com.safralogic.backend.modules.cycle.infrastructure.repository.mapper.CyclePersistenceMapperImpl;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.shared.sync.ClientRequestConflictException;
import com.safralogic.backend.shared.sync.DuplicateClientRequestException;
import com.safralogic.backend.shared.sync.SyncTestSupport;
import com.safralogic.backend.shared.sync.SyncTestSupport.Hierarchy;

/** Idempotência do início de safra contra o banco: constraint, dono e reenvio concorrente. */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, CyclePersistenceAdapter.class, CycleQueryAdapter.class, CyclePersistenceMapperImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class CycleClientRequestIdTest {

    private final UUID key = UUID.randomUUID();

    @Autowired private CyclePersistenceAdapter persistence;
    @Autowired private CycleQueryAdapter query;
    @Autowired private CycleRepository repository;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;

    private Hierarchy ana;
    private Hierarchy bruno;

    @BeforeEach
    void setup() {
        repository.deleteAll();
        ana = SyncTestSupport.persistHierarchy(em, tm, "ana");
        bruno = SyncTestSupport.persistHierarchy(em, tm, "bruno");
    }

    private Cycle cycle(Long fieldId, String createdBy, UUID requestId, CycleStatus status) {
        return Cycle.builder().fieldId(fieldId).name("Safra").culture("Soja").startDate(LocalDate.of(2026, 10, 1))
                .status(status).createdBy(createdBy).clientRequestId(requestId).build();
    }

    @Test
    void findsTheCycleOnlyForTheUserThatSentIt() {
        persistence.save(cycle(ana.fieldId(), "ana", key, CycleStatus.ACTIVE));

        assertThat(query.findByCreatorAndClientRequestId("ana", key)).isPresent();
        assertThat(query.findByCreatorAndClientRequestId("bruno", key)).isEmpty();
    }

    @Test
    void sameUserSameKey_isRejectedByTheConstraint() {
        persistence.save(cycle(ana.fieldId(), "ana", key, CycleStatus.COMPLETED));

        assertThatThrownBy(() -> persistence.save(cycle(ana.fieldId(), "ana", key, CycleStatus.COMPLETED)))
                .isInstanceOf(DuplicateClientRequestException.class);
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void otherUserMayUseTheSameUuid_andCyclesWithoutKeyNeverCollide() {
        persistence.save(cycle(ana.fieldId(), "ana", key, CycleStatus.COMPLETED));
        persistence.save(cycle(bruno.fieldId(), "bruno", key, CycleStatus.COMPLETED));
        persistence.save(cycle(ana.fieldId(), "ana", null, CycleStatus.COMPLETED));
        persistence.save(cycle(ana.fieldId(), "ana", null, CycleStatus.COMPLETED));

        assertThat(repository.count()).isEqualTo(4);
    }

    @Test
    void theSameKeyOnAnotherOwnFieldIs409() {
        // Mesmo dono, outro talhão dele: o UUID já foi gasto por outra safra.
        Hierarchy anaSecond = SyncTestSupport.persistHierarchy(em, tm, "ana");
        FieldFindPort fields = mock(FieldFindPort.class);
        when(fields.findById(any())).thenAnswer(inv -> Optional.of(Field.builder().id(inv.getArgument(0))
                .currentCrop("Soja").build()));
        GenerateCycleName names = mock(GenerateCycleName.class);
        when(names.generate(any(), any())).thenReturn("Safra");
        CreateCycleService service = new CreateCycleService(persistence, query, query, fields, names);

        service.execute(new CreateCycleDomainRequest(ana.fieldId(), "ana", key, null));

        assertThatThrownBy(() -> service.execute(new CreateCycleDomainRequest(anaSecond.fieldId(), "ana", key, null)))
                .isInstanceOf(ClientRequestConflictException.class);
    }

    @Test
    void sameKeySentConcurrently_createsOneCycleAndNeverFails() throws Exception {
        FieldFindPort fields = mock(FieldFindPort.class);
        when(fields.findById(any())).thenReturn(Optional.of(Field.builder().id(ana.fieldId()).currentCrop("Soja").build()));
        GenerateCycleName names = mock(GenerateCycleName.class);
        when(names.generate(any(), any())).thenReturn("Safra");
        CreateCycleService service = new CreateCycleService(persistence, query, query, fields, names);

        Set<Long> ids = new HashSet<>();
        for (Cycle c : SyncTestSupport.sendConcurrently(240,
                () -> service.execute(new CreateCycleDomainRequest(ana.fieldId(), "ana", key, null)))) {
            ids.add(c.getId());
        }

        assertThat(ids).hasSize(1);
        assertThat(repository.count()).isEqualTo(1);
    }
}
