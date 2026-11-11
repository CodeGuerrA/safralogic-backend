package com.safralogic.backend.shared.transaction;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class AfterCommitTest {

    private final List<String> done = new ArrayList<>();

    @AfterEach
    void clearSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void withoutTransaction_runsRightAway() {
        AfterCommit.run(() -> done.add("work"));

        assertThat(done).containsExactly("work");
    }

    @Test
    void insideTransaction_waitsForTheCommit() {
        TransactionSynchronizationManager.initSynchronization();

        AfterCommit.run(() -> done.add("work"));

        assertThat(done).isEmpty();
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        assertThat(done).containsExactly("work");
    }

    @Test
    void rolledBackTransaction_neverRuns() {
        TransactionSynchronizationManager.initSynchronization();

        AfterCommit.run(() -> done.add("work"));
        TransactionSynchronizationManager.getSynchronizations()
                .forEach(sync -> sync.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

        assertThat(done).isEmpty();
    }
}
