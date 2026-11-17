package com.safralogic.backend.modules.operation.application.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.operation.domain.dto.response.OperationAIPendingResponse;
import com.safralogic.backend.modules.operation.domain.port.PendingOperationsByFieldNameReader;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável por buscar todas as operações PENDING de um talhão pelo
 * seu nome
 * (identification) e ID do usuário.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FindPendingOperationsByFieldNameService {

    private final PendingOperationsByFieldNameReader reader;

    /**
     * Busca operações PENDING vinculadas ao nome do talhão para o usuário
     * informado.
     *
     * @param fieldName Nome (identificação) do talhão
     * @param userId    ID do usuário autenticado
     * @return Lista de operações pendentes com detalhes para a IA
     */
    public List<OperationAIPendingResponse> execute(String fieldName, String userId) {
        log.info("context=execute, action=findPendingOperationsByFieldName, fieldName={}, userId={}", fieldName,
                userId);
        return reader.findPendingByFieldNameAndUserId(fieldName, userId);
    }
}
