package com.safralogic.backend.modules.ai.application.service;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import com.safralogic.backend.modules.ai.domain.model.PendingAction;
import com.safralogic.backend.modules.ai.infrastructure.store.CaffeinePendingActionStore;

/**
 * Apoio dos testes: o serviço de ações com o armazenamento real e um relógio fixo, que guarda o que foi
 * proposto para o teste conferir e confirmar (como o clique do endpoint).
 */
public final class PendingActionFixtures {

    public static final Instant NOW = Instant.parse("2026-11-16T12:00:00Z");

    private PendingActionFixtures() {
    }

    public static final class Recorded extends CaffeinePendingActionStore {
        private final List<PendingAction> saved = new ArrayList<>();

        @Override
        public void save(PendingAction action) {
            saved.add(action);
            super.save(action);
        }

        @Override
        public boolean saveIfAbsent(PendingAction action) {
            boolean saved = super.saveIfAbsent(action);
            if (saved) {
                this.saved.add(action);
            }
            return saved;
        }

        public List<PendingAction> all() {
            return saved;
        }

        public PendingAction last() {
            return saved.get(saved.size() - 1);
        }
    }

    public static final class Setup {
        public final Recorded store = new Recorded();
        public final PendingActionService service = new PendingActionService(store, Clock.fixed(NOW, ZoneOffset.UTC),
                (conversationId, text) -> {
                });
    }

    public static Setup setup() {
        return new Setup();
    }
}
