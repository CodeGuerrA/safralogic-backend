package com.safralogic.backend.shared.testsupport;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Larga as tentativas no mesmo instante, com uma barreira. Sem ela duas chamadas lançadas em sequência terminam
 * uma antes da outra começar e o teste passa sem ter havido concorrência (vault: concurrency-and-consistency, item 8).
 * Cada tentativa devolve o resultado ou a exceção que lançou, para o teste decidir o que é vencedor e o que é recusa.
 */
public final class RaceSupport {

    private static final int TIMEOUT_SECONDS = 30;

    private RaceSupport() {
    }

    public record Outcome<T>(T value, Throwable failure) {

        public boolean succeeded() {
            return failure == null;
        }
    }

    public static <T> List<Outcome<T>> runConcurrently(List<Callable<T>> attempts) throws Exception {
        CyclicBarrier start = new CyclicBarrier(attempts.size());
        ExecutorService pool = Executors.newFixedThreadPool(attempts.size());
        try {
            List<Future<Outcome<T>>> futures = new ArrayList<>();
            for (Callable<T> attempt : attempts) {
                futures.add(pool.submit(() -> {
                    start.await(TIMEOUT_SECONDS, TimeUnit.SECONDS);
                    try {
                        return new Outcome<>(attempt.call(), null);
                    } catch (Throwable failure) {
                        return new Outcome<>(null, failure);
                    }
                }));
            }
            List<Outcome<T>> outcomes = new ArrayList<>();
            for (Future<Outcome<T>> future : futures) {
                try {
                    outcomes.add(future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS));
                } catch (ExecutionException e) {
                    throw new IllegalStateException("A tentativa não chegou a rodar", e.getCause());
                }
            }
            return outcomes;
        } finally {
            pool.shutdownNow();
        }
    }
}
