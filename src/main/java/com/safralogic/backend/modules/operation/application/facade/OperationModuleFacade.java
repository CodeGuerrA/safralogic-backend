package com.safralogic.backend.modules.operation.application.facade;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.operation.domain.dto.request.CreateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.dto.request.UpdateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.dto.response.CreateOperationResult;
import com.safralogic.backend.modules.operation.domain.entity.Operation;

import java.time.LocalDate;
import java.time.LocalTime;

public interface OperationModuleFacade {

    CreateOperationResult createOperation(CreateOperationDomainRequest request);

    Operation findOperationById(Long id, String userId);

    Page<Operation> listOperationsByField(Long fieldId, String userId, Pageable pageable);
    Page<Operation> listByCycle(Long cycleId, Pageable pageable, String userId);

    Operation updateOperation(UpdateOperationDomainRequest request);

    Operation finalizeOperation(Long id, String userId);

    /** Volta uma operação finalizada para pendente, para ser corrigida. */
    Operation reopenOperation(Long id, String userId);

    /** Altera apenas data e hora, preservando o resto da operação. */
    Operation rescheduleOperation(Long id, String userId, LocalDate newDate, LocalTime newTime);

    void deleteOperation(Long id, String userId);

    /** Restaura uma operação excluída; a posse é checada na própria consulta. */
    Operation restoreOperation(Long id, String userId);
}
