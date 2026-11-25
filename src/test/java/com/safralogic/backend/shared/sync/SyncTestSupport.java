package com.safralogic.backend.shared.sync;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;

/** Apoio dos testes de escrita do app offline: hierarquia produtor, fazenda e talhão, e envio concorrente. */
public final class SyncTestSupport {

    private SyncTestSupport() {
    }

    public record Hierarchy(Long producerId, Long farmId, Long fieldId) {
    }

    /** Cria só o produtor do dono (para testar fazenda sem pendurar talhões); devolve o id. */
    public static Long persistProducer(TestEntityManager em, PlatformTransactionManager tm, String userId) {
        Long[] out = new Long[1];
        new TransactionTemplate(tm).executeWithoutResult(status -> {
            ProducerJpaEntity producer = ProducerFixture.validJpaEntity();
            producer.setId(null);
            producer.setUserId(userId);
            producer.setEmail(UUID.randomUUID() + "@teste.com");
            producer.setDocument("doc-" + UUID.randomUUID());
            out[0] = em.persistAndFlush(producer).getId();
        });
        return out[0];
    }

    /** Cria produtor, fazenda e talhão do dono, cada um com os campos mínimos; devolve os ids. */
    public static Hierarchy persistHierarchy(TestEntityManager em, PlatformTransactionManager tm, String userId) {
        Hierarchy[] out = new Hierarchy[1];
        new TransactionTemplate(tm).executeWithoutResult(status -> {
            ProducerJpaEntity producer = ProducerFixture.validJpaEntity();
            producer.setId(null);
            producer.setUserId(userId);
            producer.setEmail(UUID.randomUUID() + "@teste.com");
            producer.setDocument("doc-" + UUID.randomUUID());
            producer = em.persistAndFlush(producer);
            FarmJpaEntity farm = em.persistAndFlush(FarmJpaEntity.builder().name("Fazenda").city("C").state("ST")
                    .producerId(producer.getId()).userId(userId).active(true).build());
            Long fieldId = em.persistAndFlush(FieldJpaEntity.builder().farmId(farm.getId()).identification("A1")
                    .area(BigDecimal.TEN).soilType("S").active(true).build()).getId();
            out[0] = new Hierarchy(producer.getId(), farm.getId(), fieldId);
        });
        return out[0];
    }

    /**
     * Dispara {@code sends} chamadas ao mesmo tempo (16 threads, largada simultânea) e devolve os
     * resultados. Qualquer exceção de uma chamada propaga daqui: é a causa de um 5xx em produção.
     */
    public static <T> List<T> sendConcurrently(int sends, Callable<T> call) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(16);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<T>> futures = new ArrayList<>();
            for (int i = 0; i < sends; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return call.call();
                }));
            }
            start.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> f : futures) {
                results.add(f.get());
            }
            return results;
        } finally {
            pool.shutdown();
        }
    }
}
