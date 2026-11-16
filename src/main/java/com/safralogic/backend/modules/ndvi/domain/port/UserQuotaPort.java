package com.safralogic.backend.modules.ndvi.domain.port;

/**
 * Cota por usuário (o {@code sub} do token, não o IP): o provedor é compartilhado e limita por IP do servidor,
 * então um usuário não pode gastar a conta de todos.
 */
public interface UserQuotaPort {

    /** Gasta uma ficha do balde de pedidos do usuário; falso quando acabaram. */
    boolean tryAcquireRequest(String userId);

    /** Reserva uma leitura em voo para o usuário; falso quando ele já está no teto. */
    boolean tryAcquireRead(String userId);

    /** Devolve a reserva de {@link #tryAcquireRead}. */
    void releaseRead(String userId);
}
