package com.safralogic.backend.modules.farm.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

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
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.safralogic.backend.modules.farm.application.service.CreateFarmService;
import com.safralogic.backend.modules.farm.domain.dto.request.CreateFarmDomainRequest;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.infrastructure.repository.FarmRepository;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmDetailsMapperImpl;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmPersistenceMapperImpl;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.port.ProducerFindPort;
import com.safralogic.backend.shared.sync.ClientRequestConflictException;
import com.safralogic.backend.shared.sync.DuplicateClientRequestException;
import com.safralogic.backend.shared.sync.ETags;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;
import com.safralogic.backend.shared.sync.PreconditionFailedException;
import com.safralogic.backend.shared.sync.SyncTestSupport;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmFieldCountEnricher;
import com.safralogic.backend.modules.field.infrastructure.repository.adapter.FieldCountsByFarmAdapter;

/** Escrita do app offline para fazenda: idempotência (constraint, dono, produtor, concorrência) e If-Match. */
@DataJpaTest
@Import({ FarmFieldCountEnricher.class, FieldCountsByFarmAdapter.class, FarmPersistenceAdapter.class, FarmQueryAdapter.class, FarmPersistenceMapperImpl.class,
        FarmDetailsMapperImpl.class, IfMatchPrecondition.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class FarmSyncWriteTest {

    private final UUID key = UUID.randomUUID();

    @Autowired private FarmPersistenceAdapter persistence;
    @Autowired private FarmQueryAdapter query;
    @Autowired private FarmRepository repository;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;

    private Long anaProducer;
    private Long brunoProducer;

    @BeforeEach
    void setup() {
        repository.deleteAll();
        anaProducer = SyncTestSupport.persistProducer(em, tm, "ana");
        brunoProducer = SyncTestSupport.persistProducer(em, tm, "bruno");
    }

    private Farm farm(Long producerId, String userId, UUID requestId) {
        return Farm.builder().name("Fazenda").city("Uberlândia").state("MG").producerId(producerId).userId(userId)
                .active(true).clientRequestId(requestId).build();
    }

    private CreateFarmService service(Long producerId, String userId) {
        ProducerFindPort producers = mock(ProducerFindPort.class);
        org.mockito.Mockito.when(producers.findById(org.mockito.ArgumentMatchers.eq(producerId),
                org.mockito.ArgumentMatchers.eq(userId))).thenReturn(Optional.of(Producer.builder().id(producerId).build()));
        return new CreateFarmService(persistence, producers, query);
    }

    @Test
    void findsTheFarmOnlyForTheUserThatSentIt() {
        persistence.save(farm(anaProducer, "ana", key));

        assertThat(query.findByUserIdAndClientRequestId("ana", key)).isPresent();
        assertThat(query.findByUserIdAndClientRequestId("bruno", key)).isEmpty();
    }

    @Test
    void sameUserSameKey_isRejectedByTheConstraint_otherUserMayReuseTheUuid() {
        persistence.save(farm(anaProducer, "ana", key));

        assertThatThrownBy(() -> persistence.save(farm(anaProducer, "ana", key)))
                .isInstanceOf(DuplicateClientRequestException.class);
        persistence.save(farm(brunoProducer, "bruno", key));
        persistence.save(farm(anaProducer, "ana", null));
        persistence.save(farm(anaProducer, "ana", null));

        assertThat(repository.count()).isEqualTo(4);
    }

    @Test
    void sameKeySentConcurrently_createsOneFarmAndNeverFails() throws Exception {
        CreateFarmService service = service(anaProducer, "ana");
        CreateFarmDomainRequest request = new CreateFarmDomainRequest("Fazenda", "Uberlândia", "MG",
                anaProducer, "ana", key);

        Set<Long> ids = new HashSet<>();
        for (Farm f : SyncTestSupport.sendConcurrently(240, () -> service.execute(request))) {
            ids.add(f.getId());
        }

        assertThat(ids).hasSize(1);
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void theSameKeyForAnotherProducerIs409() {
        Long anaSecondProducer = SyncTestSupport.persistProducer(em, tm, "ana");
        service(anaProducer, "ana").execute(new CreateFarmDomainRequest("Fazenda", "C", "MG",
                anaProducer, "ana", key));

        assertThatThrownBy(() -> service(anaSecondProducer, "ana").execute(new CreateFarmDomainRequest(
                "Outra", "C", "MG", anaSecondProducer, "ana", key)))
                .isInstanceOf(ClientRequestConflictException.class);
    }

    @Test
    void anotherUsersKeyIsInvisible_andAnotherUsersProducerIsRefusedBeforeAnyWrite() {
        service(anaProducer, "ana").execute(new CreateFarmDomainRequest("Fazenda", "C", "MG",
                anaProducer, "ana", key));
        // Bruno tenta pendurar fazenda no produtor da Ana: o produtor é buscado por dono e não existe para ele.
        CreateFarmService brunoOnAnasProducer = new CreateFarmService(persistence,
                mock(ProducerFindPort.class), query);

        assertThatThrownBy(() -> brunoOnAnasProducer.execute(new CreateFarmDomainRequest("X", "C", "MG",
                anaProducer, "bruno", key)))
                .isInstanceOf(com.safralogic.backend.modules.producer.application.exception.ProducerNotFoundException.class);
        assertThat(repository.count()).isEqualTo(1);
    }

    // ---------- If-Match ----------

    private static void asRequest(String method, String ifMatch) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, "/api/v1/farms/1");
        if (ifMatch != null) {
            request.addHeader("If-Match", ifMatch);
        }
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @Test
    void putWithStaleEtagGets412_patchWithCurrentOnePasses() {
        Farm saved = persistence.save(farm(anaProducer, "ana", null));
        String etag0 = ETags.of(saved.getCreatedAt(), saved.getUpdatedAt()).orElseThrow();
        try {
            asRequest("PATCH", etag0);
            Farm first = query.findById(saved.getId(), "ana").orElseThrow();
            first.update("Renomeada", first.getCity(), first.getState()); // sem mudança o Hibernate nem faz UPDATE
            Farm after = persistence.update(first);
            String etag1 = ETags.of(after.getCreatedAt(), after.getUpdatedAt()).orElseThrow();
            assertThat(etag1).isNotEqualTo(etag0);

            asRequest("PUT", etag0); // quem ainda tem a versão antiga
            Farm second = query.findById(saved.getId(), "ana").orElseThrow();
            second.update("Outra", second.getCity(), second.getState());
            assertThatThrownBy(() -> persistence.update(second)).isInstanceOf(PreconditionFailedException.class);

            asRequest("PUT", etag1);
            Farm third = query.findById(saved.getId(), "ana").orElseThrow();
            third.update("Terceira", third.getCity(), third.getState());
            persistence.update(third);
            assertThat(query.findById(saved.getId(), "ana").orElseThrow().getName()).isEqualTo("Terceira");
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
    }

    @Test
    @Transactional(propagation = Propagation.REQUIRED) // o lock pessimista exige transação aberta
    void theUpdateLockOnlyReachesTheOwnersRow() {
        Farm saved = persistence.save(farm(anaProducer, "ana", null));

        assertThat(repository.lockByIdAndUserId(saved.getId(), "bruno")).isEmpty();
        assertThat(repository.lockByIdAndUserId(saved.getId(), "ana")).isPresent();
    }
}
