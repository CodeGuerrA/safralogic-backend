package com.safralogic.backend.modules.ai.infrastructure.store;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import com.safralogic.backend.modules.ai.application.port.SuspendedTaskStore;
import com.safralogic.backend.modules.ai.application.service.ChatRetention;
import com.safralogic.backend.modules.ai.application.task.SuspendedTask;

/**
 * Guarda em memória, como o {@code CaffeinePendingActionStore}. A chave é a pessoa: uma tarefa em espera por
 * pessoa, que expira com a conversa ({@link ChatRetention#IDLE}). A retirada é atômica, então duas chamadas simultâneas recebem uma tarefa só.
 */
@Component
public class CaffeineSuspendedTaskStore implements SuspendedTaskStore {

    private static final long MAXIMUM_SIZE = 1000;

    private final Cache<String, SuspendedTask> byUser;

    public CaffeineSuspendedTaskStore() {
        this(Ticker.systemTicker());
    }

    /** Construtor de teste: o relógio entra por fora para o teste avançar o tempo. */
    CaffeineSuspendedTaskStore(Ticker ticker) {
        this.byUser = Caffeine.newBuilder()
                .expireAfterWrite(ChatRetention.IDLE)
                .maximumSize(MAXIMUM_SIZE)
                .ticker(ticker)
                .build();
    }

    @Override
    public void put(String userId, SuspendedTask task) {
        byUser.put(userId, task);
    }

    @Override
    public Optional<SuspendedTask> find(String userId) {
        return Optional.ofNullable(byUser.getIfPresent(userId));
    }

    @Override
    public Optional<SuspendedTask> take(String userId) {
        return Optional.ofNullable(byUser.asMap().remove(userId));
    }

    @Override
    public void discard(String userId) {
        byUser.invalidate(userId);
    }
}
