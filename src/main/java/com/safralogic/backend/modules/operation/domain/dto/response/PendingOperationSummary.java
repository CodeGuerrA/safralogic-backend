package com.safralogic.backend.modules.operation.domain.dto.response;

import java.time.LocalDate;

import com.safralogic.backend.modules.operation.domain.enums.OperationType;

/**
 * Operação pendente com o dono e os nomes de talhão e fazenda, para quem precisa olhar as operações de
 * todos os usuários de uma vez (o job de alertas). Não serve a tela: ela usa {@link OperationResponseDetails}.
 */
public record PendingOperationSummary(
        Long operationId,
        String userId,
        Long fieldId,
        String fieldName,
        Long farmId,
        String farmName,
        OperationType type,
        LocalDate date,
        /** Plantio cujo retrato do ZARC diz que a data está fora da janela; falso nos demais. */
        boolean zarcOutOfWindow) {
}
