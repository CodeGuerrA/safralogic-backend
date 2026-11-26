package com.safralogic.backend.modules.operation.application.facade;

import com.safralogic.backend.modules.operation.domain.entity.Operation;

/** Papel de quem conclui uma operação e desfaz a conclusão (hoje, o assistente). Confere o dono em cada chamada. */
public interface OperationCompleter extends OwnedOperationFinder {

    /**
     * Finaliza a operação guardando o relato do que foi feito. Relato {@code null} é o cliente antigo (o app do
     * celular, que ainda não manda o relato): finaliza sem relato. Relato só de espaços é recusado.
     */
    Operation finalizeOperation(Long id, String userId, String completionNotes);

    /** Volta uma operação finalizada para pendente, para ser corrigida. */
    Operation reopenOperation(Long id, String userId);
}
