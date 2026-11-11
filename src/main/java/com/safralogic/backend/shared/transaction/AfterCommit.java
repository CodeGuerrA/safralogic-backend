package com.safralogic.backend.shared.transaction;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Agenda trabalho para depois do commit da transação em curso: o lugar do efeito externo (e-mail,
 * storage) que não pode acontecer se a gravação for desfeita.
 */
public final class AfterCommit {

    private AfterCommit() {
    }

    /**
     * Roda depois do commit; se a transação for desfeita, não roda. Sem transação ativa, o que já foi
     * gravado está confirmado e o trabalho roda na hora. Exceção do trabalho sobe para quem abriu a
     * transação, com a gravação já confirmada: quem agenda trata a própria falha.
     */
    public static void run(Runnable work) {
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
