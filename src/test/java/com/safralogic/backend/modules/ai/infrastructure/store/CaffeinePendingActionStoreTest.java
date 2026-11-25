package com.safralogic.backend.modules.ai.infrastructure.store;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.domain.enums.ActionType;
import com.safralogic.backend.modules.ai.domain.enums.PendingActionKind;
import com.safralogic.backend.modules.ai.domain.model.PendingAction;
import com.safralogic.backend.modules.ai.domain.port.PendingActionPort;
import com.safralogic.backend.modules.ai.domain.port.PendingActionQuery;

class CaffeinePendingActionStoreTest {

    private final CaffeinePendingActionStore store = new CaffeinePendingActionStore();

    private static PendingAction proposalOf(String ownerId) {
        return PendingAction.proposal(ownerId, ownerId, ActionType.CREATE, List.of("Criar fazenda"), null, () -> null,
                Instant.parse("2026-11-16T12:00:00Z"), Duration.ofMinutes(10));
    }

    @Test
    void hasPendingFor_savedForAnotherOwner_isTrueOnlyForTheOwner() {
        store.save(proposalOf("u1"));

        assertThat(store.hasPendingFor("u1")).isTrue();
        assertThat(store.hasPendingFor("u2")).isFalse();
    }

    @Test
    void hasPendingFor_throughTheNarrowQueryPort_seesWhatTheStoragePortSaved() {
        PendingActionPort storage = store;
        PendingActionQuery query = store;

        storage.save(proposalOf("u1"));

        assertThat(query.hasPendingFor("u1")).isTrue();
        assertThat(query.hasPendingFor("u2")).isFalse();
    }

    @Test
    void hasPendingFor_afterTake_isFalse() {
        PendingAction action = proposalOf("u1");
        store.save(action);

        store.takeIfOwner(action.id(), "u1", PendingActionKind.PROPOSAL);

        assertThat(store.hasPendingFor("u1")).isFalse();
    }
}
