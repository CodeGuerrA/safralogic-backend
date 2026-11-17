package com.safralogic.backend.modules.operation.domain.port;

import java.util.List;

import com.safralogic.backend.modules.operation.domain.entity.Operation;

/** Papel de quem lê todas as operações ativas de um talhão (a cascata de soft delete). */
public interface OperationsByFieldReader {

    /**
     * Retorna todas as operações ativas de um talhão (sem paginação).
     * Utilizado exclusivamente na cascata de soft delete.
     *
     * @param fieldId ID do talhão dono das operações
     * @return lista de operações ativas vinculadas ao talhão
     */
    List<Operation> findByFieldId(Long fieldId);
}
