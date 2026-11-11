package com.safralogic.backend.modules.user.application.orchestrator;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Agenda trabalho para depois que a transação em curso termina. Sem transação ativa, o que já foi gravado
 * está confirmado e o trabalho roda na hora.
 */
final class AfterTransaction {

    private AfterTransaction() {
    }

    /** Roda depois do commit; se a transação for desfeita, não roda. */
    static void commit(Runnable work) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            work.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                work.run();
            }
        });
    }
}
