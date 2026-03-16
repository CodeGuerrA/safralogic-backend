package com.safralogic.backend.modules.operation.domain.port;

import com.safralogic.backend.modules.operation.domain.entity.Operation;

/**
 * Port de atualização para operações.
 * Define o contrato para atualizar dados de uma operação existente.
 */
public interface OperationUpdatePort {
    /**
     * Persiste as alterações de uma operação existente no banco.
     *
     * @param operation entidade de domínio com os dados atualizados
     * @return operação atualizada
     */
    Operation update(Operation operation);
}
