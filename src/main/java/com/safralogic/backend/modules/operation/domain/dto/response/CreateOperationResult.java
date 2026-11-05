package com.safralogic.backend.modules.operation.domain.dto.response;

import com.safralogic.backend.modules.operation.domain.entity.Operation;

/**
 * Resultado da criação de operação. {@code created} é falso quando o envio repetia um
 * clientRequestId já aceito: nada foi criado e {@code operation} é a operação da primeira vez.
 */
public record CreateOperationResult(Operation operation, boolean created) {
}
