package com.safralogic.backend.modules.ai.infrastructure.store;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

import com.github.benmanes.caffeine.cache.Ticker;
import com.safralogic.backend.modules.ai.application.task.CollectedItem;
import com.safralogic.backend.modules.ai.application.task.SuspendedTask;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

class CaffeineSuspendedTaskStoreTest {

    private final AtomicLong nanos = new AtomicLong();
    private final Ticker ticker = nanos::get;
    private final CaffeineSuspendedTaskStore store = new CaffeineSuspendedTaskStore(ticker);

    private static SuspendedTask task(String title) {
        return new SuspendedTask(FlowState.FARM_ACTIVE, RouteDecision.FARM, title,
                List.of(new CollectedItem("Nome", "Fazenda Boa Vista")), List.of("Município"));
    }

    @Test
    void put_sameUser_replacesThePrevious() {
        store.put("u1", task("Primeira"));
        store.put("u1", task("Segunda"));

        assertThat(store.find("u1")).map(SuspendedTask::title).contains("Segunda");
    }

    @Test
    void take_storedTask_removesAndReturnsIt() {
        store.put("u1", task("Fazenda"));

        assertThat(store.take("u1")).isPresent();
        assertThat(store.take("u1")).isEmpty();
        assertThat(store.find("u1")).isEmpty();
    }

    @Test
    void discard_storedTask_removesIt() {
        store.put("u1", task("Fazenda"));

        store.discard("u1");

        assertThat(store.find("u1")).isEmpty();
    }

    @Test
    void find_after30Minutes_expires() {
        store.put("u1", task("Fazenda"));

        nanos.addAndGet(Duration.ofMinutes(30).plusSeconds(1).toNanos());

        assertThat(store.find("u1")).isEmpty();
    }

    @Test
    void take_after30Minutes_isEmpty() {
        store.put("u1", task("Fazenda"));

        nanos.addAndGet(Duration.ofMinutes(30).plusSeconds(1).toNanos());

        assertThat(store.take("u1")).isEmpty();
    }

    @Test
    void find_justBefore30Minutes_isStillPresent() {
        store.put("u1", task("Fazenda"));

        nanos.addAndGet(Duration.ofMinutes(30).minusSeconds(1).toNanos());

        assertThat(store.find("u1")).isPresent();
    }

    @Test
    void take_concurrentCalls_returnsTheTaskOnce() throws Exception {
        store.put("u1", task("Fazenda"));
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<Optional<SuspendedTask>>> results = List.of(
                    pool.submit(() -> {
                        start.await();
                        return store.take("u1");
                    }),
                    pool.submit(() -> {
                        start.await();
                        return store.take("u1");
                    }));
            start.countDown();

            long received = 0;
            for (Future<Optional<SuspendedTask>> result : results) {
                if (result.get().isPresent()) {
                    received++;
                }
            }
            assertThat(received).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void find_otherUser_isIsolated() {
        store.put("u1", task("Fazenda"));

        assertThat(store.find("u2")).isEmpty();
        assertThat(store.take("u2")).isEmpty();
        assertThat(store.find("u1")).isPresent();
    }

    @Test
    void put_moreThan1000People_keepsAllUpToTheConversationMemoryCeiling() {
        for (int i = 0; i < 3000; i++) {
            store.put("u" + i, task("Fazenda"));
        }

        long present = java.util.stream.IntStream.range(0, 3000).filter(i -> store.find("u" + i).isPresent()).count();
        assertThat(present).isEqualTo(3000);
    }
}
