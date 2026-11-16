package com.safralogic.backend.modules.alert.domain.port;

import com.safralogic.backend.modules.alert.domain.entity.Alert;

public interface AlertSavePort {

    /**
     * Grava o alerta se ainda não existe um com a mesma chave para o usuário (aberto ou já resolvido).
     *
     * @return {@code true} se gravou; {@code false} se a chave já existia (inclusive quando outra instância
     *         gravou no mesmo instante e o banco recusou a duplicata)
     */
    boolean saveIfAbsent(Alert alert);
}
