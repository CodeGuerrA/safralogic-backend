package com.safralogic.backend.modules.operation.application.facade;

import java.time.LocalDate;
import java.time.LocalTime;

import com.safralogic.backend.modules.operation.domain.dto.request.CreateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.dto.response.CreateOperationResult;
import com.safralogic.backend.modules.operation.domain.entity.Operation;

/** Papel de quem cria e reagenda operações e lê o estado atual antes (hoje, as ferramentas do assistente). */
public interface OperationRegistrar extends OwnedOperationFinder {

    CreateOperationResult createOperation(CreateOperationDomainRequest request);

    /** Altera apenas data e hora, preservando o resto da operação. */
    Operation rescheduleOperation(Long id, String userId, LocalDate newDate, LocalTime newTime);
}
