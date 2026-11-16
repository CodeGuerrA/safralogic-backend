package com.safralogic.backend.modules.user.domain.port.emailchange;

import java.time.Duration;
import java.util.Optional;

import com.safralogic.backend.modules.user.domain.dto.PendingEmailChange;

/**
 * Guarda a troca de e-mail pendente. Há uma por usuário: pedir de novo substitui a anterior e
 * invalida os links dela. Cada link só pode ser usado uma vez.
 */
public interface EmailChangePort {

    /** Grava a troca pendente do usuário, descartando a anterior, e a apaga sozinha ao fim do prazo. */
    void save(PendingEmailChange pending, Duration validity);

    Optional<PendingEmailChange> findByUser(String userId);

    /**
     * Gasta o link de confirmação: a busca e a remoção são uma operação só, então dois cliques ao
     * mesmo tempo nunca confirmam duas vezes. A troca inteira some junto (o link irmão também deixa de valer).
     * Vazio se o hash é desconhecido, expirou ou já foi usado.
     */
    Optional<PendingEmailChange> consumeByConfirmHash(String confirmHash);

    /** Igual a {@link #consumeByConfirmHash}, para o link de cancelamento enviado ao e-mail antigo. */
    Optional<PendingEmailChange> consumeByCancelHash(String cancelHash);

    /** Cancela a troca pendente do usuário, se houver. */
    void discard(String userId);
}
