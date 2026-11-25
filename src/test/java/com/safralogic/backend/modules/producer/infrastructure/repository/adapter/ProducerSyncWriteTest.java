package com.safralogic.backend.modules.producer.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.ArrayList;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.safralogic.backend.modules.producer.application.service.CreateProducerService;
import com.safralogic.backend.modules.producer.application.validator.ProducerDocumentValidator;
import com.safralogic.backend.modules.producer.application.validator.ProducerEmailValidator;
import com.safralogic.backend.modules.producer.domain.dto.request.CreateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.enums.DocumentType;
import com.safralogic.backend.modules.producer.infrastructure.repository.ProducerRepository;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerMapperDetailsImpl;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerPersistenceMapperImpl;
import com.safralogic.backend.shared.sync.DuplicateClientRequestException;
import com.safralogic.backend.shared.sync.ETags;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;
import com.safralogic.backend.shared.sync.PreconditionFailedException;
import com.safralogic.backend.shared.sync.SyncTestSupport;
import com.safralogic.backend.modules.producer.application.service.DocumentHashingUtil;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerFarmCountEnricher;
import com.safralogic.backend.modules.farm.infrastructure.repository.adapter.FarmCountsByProducerAdapter;

/** Escrita do app offline para produtor: idempotência (constraint, dono, concorrência) e If-Match atômico. */
@DataJpaTest
@Import({ ProducerFarmCountEnricher.class, FarmCountsByProducerAdapter.class, ProducerPersistenceAdapter.class, ProducerQueryAdapter.class, ProducerPersistenceMapperImpl.class,
        ProducerMapperDetailsImpl.class, IfMatchPrecondition.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ProducerSyncWriteTest {

    private final UUID key = UUID.randomUUID();

    @Autowired private ProducerPersistenceAdapter persistence;
    @Autowired private ProducerQueryAdapter query;
    @Autowired private ProducerRepository repository;

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    private Producer producer(String userId, UUID requestId) {
        String unique = UUID.randomUUID().toString();
        return Producer.builder().name("João").email(unique + "@teste.com").document("doc-" + unique)
                .documentType(DocumentType.CPF).userId(userId).clientRequestId(requestId).build();
    }

    private CreateProducerService service(String fixedEmail) {
        ProducerEmailValidator email = mock(ProducerEmailValidator.class);
        when(email.validate(anyString(), anyString())).thenAnswer(inv -> inv.getArgument(0));
        ProducerDocumentValidator document = mock(ProducerDocumentValidator.class);
        when(document.validate(anyString(), anyString())).thenAnswer(inv -> inv.getArgument(0));
        DocumentHashingUtil hashing = mock(DocumentHashingUtil.class);
        when(hashing.hash(anyString())).thenAnswer(inv -> inv.getArgument(0));
        return new CreateProducerService(persistence, query, email, document, hashing);
    }

    @Test
    void findsTheProducerOnlyForTheUserThatSentIt() {
        persistence.save(producer("ana", key));

        assertThat(query.findByUserIdAndClientRequestId("ana", key)).isPresent();
        assertThat(query.findByUserIdAndClientRequestId("bruno", key)).isEmpty();
    }

    @Test
    void sameUserSameKey_isRejectedByTheConstraint_otherUserMayReuseTheUuid() {
        persistence.save(producer("ana", key));

        assertThatThrownBy(() -> persistence.save(producer("ana", key)))
                .isInstanceOf(DuplicateClientRequestException.class);
        persistence.save(producer("bruno", key));
        persistence.save(producer("ana", null));
        persistence.save(producer("ana", null));

        assertThat(repository.count()).isEqualTo(4);
    }

    @Test
    void sameKeySentConcurrently_createsOneProducerAndNeverFails() throws Exception {
        CreateProducerService service = service(null);
        CreateProducerDomainRequest request = new CreateProducerDomainRequest("João", "mesmo@teste.com", null,
                "doc-unico", DocumentType.CPF, "ana", key);

        Set<Long> ids = new HashSet<>();
        for (Producer p : SyncTestSupport.sendConcurrently(240, () -> service.execute(request))) {
            ids.add(p.getId());
        }

        assertThat(ids).hasSize(1);
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void theKeyOfAnotherUserIsInvisible_soTheSecondUserCreatesTheirOwn() {
        CreateProducerService service = service(null);
        Producer anas = service.execute(new CreateProducerDomainRequest("Ana P", "a@teste.com", null, "d1",
                DocumentType.CPF, "ana", key));

        Producer brunos = service.execute(new CreateProducerDomainRequest("Bruno P", "b@teste.com", null, "d2",
                DocumentType.CPF, "bruno", key));

        assertThat(brunos.getId()).isNotEqualTo(anas.getId());
        assertThat(brunos.getUserId()).isEqualTo("bruno");
    }

    // ---------- If-Match ----------

    private static void asRequest(String method, String ifMatch) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, "/api/v1/producers/1");
        if (ifMatch != null) {
            request.addHeader("If-Match", ifMatch);
        }
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @Test
    void putWithStaleEtagGets412_andNothingIsWritten() {
        Producer saved = persistence.save(producer("ana", null));
        String etag0 = ETags.of(saved.getCreatedAt(), saved.getUpdatedAt()).orElseThrow();
        try {
            asRequest("PUT", etag0);
            Producer first = query.findById(saved.getId(), "ana").orElseThrow();
            first.update("Primeiro", first.getEmail(), null, first.getDocument(), first.getDocumentType());
            Producer after = persistence.update(first);
            assertThat(ETags.of(after.getCreatedAt(), after.getUpdatedAt()).orElseThrow()).isNotEqualTo(etag0);

            Producer second = query.findById(saved.getId(), "ana").orElseThrow();
            second.update("Segundo", second.getEmail(), null, second.getDocument(), second.getDocumentType());
            assertThatThrownBy(() -> persistence.update(second)).isInstanceOf(PreconditionFailedException.class);
            assertThat(query.findById(saved.getId(), "ana").orElseThrow().getName()).isEqualTo("Primeiro");
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
    }

    @Test
    void twoSimultaneousPutsWithTheSameEtag_exactlyOneWins() throws Exception {
        Producer saved = persistence.save(producer("ana", null));
        String etag0 = ETags.of(saved.getCreatedAt(), saved.getUpdatedAt()).orElseThrow();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> futures = new ArrayList<>();
        for (String name : List.of("de A", "de B")) {
            futures.add(pool.submit(() -> {
                try {
                    asRequest("PUT", etag0);
                    Producer mine = query.findById(saved.getId(), "ana").orElseThrow();
                    mine.update(name, mine.getEmail(), null, mine.getDocument(), mine.getDocumentType());
                    start.await();
                    persistence.update(mine);
                    return "ok";
                } catch (PreconditionFailedException e) {
                    return "412";
                } finally {
                    RequestContextHolder.resetRequestAttributes();
                }
            }));
        }
        start.countDown();
        List<String> outcomes = new ArrayList<>();
        for (Future<String> f : futures) {
            outcomes.add(f.get());
        }
        pool.shutdown();

        assertThat(outcomes).containsExactlyInAnyOrder("ok", "412");
    }

    @Test
    @Transactional(propagation = Propagation.REQUIRED) // o lock pessimista exige transação aberta
    void theUpdateLockOnlyReachesTheOwnersRow() {
        Producer anas = persistence.save(producer("ana", null));
        try {
            asRequest("PUT", "*");
            // A posse é checada antes, no serviço (findById por dono); o lock também filtra por dono,
            // então o userId de outra pessoa nunca trava nem enxerga a linha da Ana.
            assertThat(repository.lockByIdAndUserId(anas.getId(), "bruno")).isEmpty();
            assertThat(repository.lockByIdAndUserId(anas.getId(), "ana")).isPresent();
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
    }
}
