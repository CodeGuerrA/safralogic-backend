package com.safralogic.backend.modules.operation.application.facade;

import com.safralogic.backend.modules.operation.domain.entity.Operation;

/** Papel de quem lê a operação do dono travando a linha (hoje, o estoque, que depende do status dela). */
public interface LockedOperationFinder extends OwnedOperationFinder {

    /**
     * Como {@link #findOperationById}, travando a operação até o fim da transação: quem muda algo que depende do
     * status dela (os insumos) espera a finalização ou a reabertura em curso. Chamar dentro de uma transação.
     */
    Operation findOperationByIdForUpdate(Long id, String userId);
}
