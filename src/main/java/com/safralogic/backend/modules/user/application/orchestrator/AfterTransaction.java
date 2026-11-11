package com.safralogic.backend.modules.user.application.orchestrator;

import lombok.extern.slf4j.Slf4j;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Agenda trabalho para depois que a transação em curso termina.
 */
@Slf4j
final class AfterTransaction {

    private AfterTransaction() {
    }

    /**
     * Roda depois do commit; se a transação for desfeita, não roda. Sem transação ativa, o que já foi
     * gravado está confirmado e o trabalho roda na hora.
     */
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

    /**
     * Roda se a transação for desfeita (exceção no corpo, ouvinte síncrono que falha, falha no commit): é
     * a compensação de um efeito externo que já aconteceu antes do commit. Estado desconhecido (o commit
     * pode ou não ter valido) não compensa, para não desfazer algo que foi gravado; fica o erro no log.
     * Sem transação ativa não há o que desfazer e nada é agendado. Falha da compensação é registrada e
     * não troca a falha original.
     */
    static void rollback(String description, Runnable compensation) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    try {
                        compensation.run();
                        log.warn("Transação desfeita; compensado no provedor de identidade: {}", description);
                    } catch (RuntimeException e) {
                        log.error("Transação desfeita e a compensação falhou, o provedor de identidade ficou "
                                + "divergente do banco: {}", description, e);
                    }
                } else if (status == STATUS_UNKNOWN) {
                    log.error("Resultado da transação desconhecido; sem compensação, confira o provedor de "
                            + "identidade: {}", description);
                }
            }
        });
    }
}
