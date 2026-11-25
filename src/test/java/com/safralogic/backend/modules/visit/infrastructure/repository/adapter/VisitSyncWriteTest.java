package com.safralogic.backend.modules.visit.infrastructure.repository.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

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

import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.mapper.AgriculturalLibraryPersistenceMapperImpl;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.visit.application.service.CreateVisitService;
import com.safralogic.backend.modules.visit.application.service.VisitDiagnosticItemsResolver;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitResult;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.infrastructure.repository.VisitRepository;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitDiagnosticItemPersistenceMapperImpl;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitPersistenceMapperImpl;
import com.safralogic.backend.shared.sync.ETags;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;
import com.safralogic.backend.shared.sync.PreconditionFailedException;

/**
 * Escrita pelo app offline, contra o banco (H2) e os adapters de verdade:
 * reenvio concorrente da criação (a barreira é a constraint) e If-Match atômico em dois PUT simultâneos.
 */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, VisitQueryAdapter.class, VisitPersistenceAdapter.class, VisitPersistenceMapperImpl.class,
        VisitDiagnosticItemPersistenceMapperImpl.class, AgriculturalLibraryPersistenceMapperImpl.class,
        IfMatchPrecondition.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED) // cada save() abre a própria transação, como em produção
class VisitSyncWriteTest {

    @Autowired private VisitQueryAdapter query;
    @Autowired private VisitPersistenceAdapter persistence;
    @Autowired private VisitRepository repository;

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    private CreateVisitService realService() {
        FieldFindPort fields = mock(FieldFindPort.class);
        when(fields.findById(any())).thenReturn(Optional.of(Field.builder().id(7L).build()));
        CycleFindPort cycles = mock(CycleFindPort.class);
        when(cycles.findActiveByFieldId(any())).thenReturn(Optional.of(Cycle.builder().id(5L).build()));
        return new CreateVisitService(persistence, query, fields, cycles, cycles,
                new VisitDiagnosticItemsResolver(mock(FindAgriLibraryPort.class)),
                mock(com.safralogic.backend.modules.visit.application.service.VisitAccessGuard.class));
    }

    @Test
    void sameClientRequestIdSentConcurrently_createsOneVisitAndNeverFails() throws Exception {
        CreateVisitService service = realService();
        UUID key = UUID.randomUUID();
        int sends = 240;
        ExecutorService pool = Executors.newFixedThreadPool(16);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<CreateVisitResult>> futures = new ArrayList<>();
        for (int i = 0; i < sends; i++) {
            futures.add(pool.submit((Callable<CreateVisitResult>) () -> {
                start.await();
                return service.execute(new CreateVisitDomainRequest(7L, "ana", "V", LocalDate.of(2026, 3, 21),
                        null, null, null, null, key));
            }));
        }
        start.countDown();
        int created = 0;
        Set<Long> ids = new HashSet<>();
        for (Future<CreateVisitResult> f : futures) {
            CreateVisitResult r = f.get(); // qualquer exceção (a causa de um 5xx) falha o teste aqui
            ids.add(r.visit().getId());
            if (r.created()) {
                created++;
            }
        }
        pool.shutdown();

        assertThat(created).isEqualTo(1);
        assertThat(ids).hasSize(1);
        assertThat(repository.count()).isEqualTo(1);
    }

    // ---------- If-Match ----------

    private Visit saved() {
        return persistence.save(Visit.builder().fieldId(7L).cycleId(5L).title("Visita").date(LocalDate.of(2026, 3, 21))
                .startTime(LocalTime.NOON).userId("ana").status(VisitStatus.OPEN).build());
    }

    private static void asRequest(String method, String ifMatch) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, "/api/v1/visits/1");
        if (ifMatch != null) {
            request.addHeader("If-Match", ifMatch);
        }
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @Test
    void putWithTheCurrentEtag_isSaved_andTheNextOneWithTheOldEtagGets412() {
        Visit v = saved();
        String etag0 = ETags.of(v.getCreatedAt(), v.getUpdatedAt()).orElseThrow();
        try {
            asRequest("PUT", etag0);
            Visit first = query.findById(v.getId()).orElseThrow();
            first.update("Novo título", null, null, null);
            Visit afterUpdate = persistence.save(first);

            assertThat(ETags.of(afterUpdate.getCreatedAt(), afterUpdate.getUpdatedAt())).isNotEqualTo(Optional.of(etag0));

            Visit again = query.findById(v.getId()).orElseThrow();
            again.update("Outro título", null, null, null);
            assertThatThrownBy(() -> persistence.save(again)).isInstanceOf(PreconditionFailedException.class);
            assertThat(query.findById(v.getId()).orElseThrow().getTitle()).isEqualTo("Novo título");
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
    }

    @Test
    void putWithoutIfMatch_behavesAsBefore() {
        Visit v = saved();
        try {
            asRequest("PUT", null);
            Visit a = query.findById(v.getId()).orElseThrow();
            a.update("A", null, null, null);
            persistence.save(a);
            Visit b = query.findById(v.getId()).orElseThrow();
            b.update("B", null, null, null);
            persistence.save(b);

            assertThat(query.findById(v.getId()).orElseThrow().getTitle()).isEqualTo("B");
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
    }

    @Test
    void twoSimultaneousPutsWithTheSameEtag_exactlyOneWins() throws Exception {
        Visit v = saved();
        String etag0 = ETags.of(v.getCreatedAt(), v.getUpdatedAt()).orElseThrow();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> futures = new ArrayList<>();
        for (String title : List.of("de A", "de B")) {
            futures.add(pool.submit(() -> {
                try {
                    asRequest("PUT", etag0);
                    Visit mine = query.findById(v.getId()).orElseThrow(); // os dois leem a versão 0
                    mine.update(title, null, null, null);
                    start.await();
                    persistence.save(mine);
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
}
