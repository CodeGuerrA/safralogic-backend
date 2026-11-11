package com.safralogic.backend.modules.operation.application.service;

import java.math.BigDecimal;

import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.application.exception.OperationBusinessException;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;

/** Regra única: a área da operação não passa da área do talhão. Vale na criação e na edição. */
final class OperationAreaPolicy {

    private OperationAreaPolicy() {
    }

    static void requireWithin(BigDecimal operationArea, Field field, Long operationId) {
        if (operationArea.compareTo(field.getArea()) > 0) {
            String message = String.format(
                    "A área da operação (%.2f ha) não pode ser maior que a área do talhão '%s' (%.2f ha).",
                    operationArea, field.getIdentification(), field.getArea());
            throw new OperationBusinessException(OperationErrorCode.OPERATION_INVALID_AREA, message, operationId);
        }
    }
}
