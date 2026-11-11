package com.safralogic.backend.modules.visit.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.visit.domain.entity.Visit;

/** Leitura com trava, para quem lê, altera e grava a visita na mesma transação. */
public interface VisitLockPort {

    /**
     * Busca a visita e trava a linha até o fim da transação de quem chama (SELECT ... FOR UPDATE). O segundo
     * envio de foto simultâneo espera o primeiro gravar e lê a lista já com a foto dele. Precisa de transação
     * aberta no chamador.
     */
    Optional<Visit> findByIdForUpdate(Long id);
}
