package com.safralogic.backend.modules.operation.domain.port;

import java.util.List;

import com.safralogic.backend.modules.operation.domain.dto.response.OperationAIPendingResponse;

/** Papel de quem lista as operações pendentes de um talhão pelo nome, para o assistente. */
public interface PendingOperationsByFieldNameReader {

    /**
     * Busca operações com status PENDING por nome de talhão e ID de usuário.
     *
     * @param fieldName Nome (parcial) do talhão
     * @param userId    ID do usuário
     * @return Lista de operações encontradas
     */
    List<OperationAIPendingResponse> findPendingByFieldNameAndUserId(String fieldName, String userId);
}
