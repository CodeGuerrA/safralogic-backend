package com.safralogic.backend.modules.operation.application.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.operation.domain.dto.response.OperationResponseDetails;
import com.safralogic.backend.modules.operation.domain.port.OperationFieldDetailsListPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável por buscar todas as operações de um talhão pelo seu nome
 * (identification).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FindOperationsByFieldNameService {

    private final OperationFieldDetailsListPort listPort;

    /**
     * Busca operações vinculadas ao nome do talhão para o usuário informado.
     *
     * @param fieldName Nome (identificação) do talhão
     * @param userId    ID do usuário autenticado
     * @return Lista de detalhes das operações encontradas
     */
    public List<OperationResponseDetails> execute(String fieldName, String userId) {
        log.info("context=execute, action=findOperationsByFieldName, fieldName={}, userId={}", fieldName, userId);
        return listPort.listDetailsByFieldNameAndUserId(fieldName, userId);
    }
}
