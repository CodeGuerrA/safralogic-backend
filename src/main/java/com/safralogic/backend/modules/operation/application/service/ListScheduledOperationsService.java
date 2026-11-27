package com.safralogic.backend.modules.operation.application.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.operation.domain.dto.response.OperationResponseDetails;
import com.safralogic.backend.modules.operation.domain.port.ScheduledOperationListPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável por listar todas as operações agendadas de um usuário.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ListScheduledOperationsService {

    private final ScheduledOperationListPort listPort;

    /**
     * Lista todas as operações pendentes do usuário, as atrasadas inclusive.
     *
     * @param userId ID do usuário autenticado
     * @return Lista de detalhes das operações agendadas
     */
    public List<OperationResponseDetails> execute(String userId) {
        log.info("context=execute, action=listScheduledOperations, userId={}", userId);
        return listPort.listScheduledDetailsByUserId(userId);
    }
}
