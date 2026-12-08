package com.safralogic.backend.modules.ai.infrastructure.store;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.stereotype.Component;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.safralogic.backend.modules.ai.domain.enums.PendingActionKind;
import com.safralogic.backend.modules.ai.domain.model.PendingAction;
import com.safralogic.backend.modules.ai.domain.port.PendingActionPort;
import com.safralogic.backend.modules.ai.domain.port.PendingActionQuery;

/**
 * Guarda em memória, como o {@code FlowStateService}. A chave é o DONO: uma ação por pessoa por construção
 * (a nova troca a anterior) e o id de outra pessoa nunca alcança a ação de quem chama.
 */
@Component
public class CaffeinePendingActionStore implements PendingActionPort, PendingActionQuery {

    private final Cache<String, PendingAction> byOwner = Caffeine.newBuilder()
            .expireAfterWrite(PendingAction.VALIDITY)
            .maximumSize(5000)
            .build();

    @Override
    public void save(PendingAction action) {
        byOwner.put(action.ownerId(), action);
    }

    @Override
    public boolean saveIfAbsent(PendingAction action) {
        return byOwner.asMap().putIfAbsent(action.ownerId(), action) == null;
    }

    @Override
    public Optional<PendingAction> takeIfOwner(UUID id, String ownerId, PendingActionKind kind) {
        AtomicReference<PendingAction> taken = new AtomicReference<>();
        byOwner.asMap().computeIfPresent(ownerId, (owner, current) -> {
            if (current.id().equals(id) && current.kind() == kind) {
                taken.set(current);
                return null;
            }
            return current;
        });
        return Optional.ofNullable(taken.get());
    }

    @Override
    public Optional<PendingAction> findIfOwner(UUID id, String ownerId, PendingActionKind kind) {
        return Optional.ofNullable(byOwner.getIfPresent(ownerId))
                .filter(current -> current.id().equals(id) && current.kind() == kind);
    }

    @Override
    public boolean hasPendingFor(String ownerId) {
        return byOwner.getIfPresent(ownerId) != null;
    }
}
