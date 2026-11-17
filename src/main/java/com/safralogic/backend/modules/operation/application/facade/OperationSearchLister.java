package com.safralogic.backend.modules.operation.application.facade;

import java.util.List;

import com.safralogic.backend.modules.operation.domain.dto.response.OperationAIPendingResponse;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationResponseDetails;

/** Papel de quem procura operações do usuário por nome de talhão ou na agenda (hoje, o assistente). */
public interface OperationSearchLister {

    /** Operações do talhão pelo nome (busca do assistente); só do usuário. */
    List<OperationResponseDetails> listByFieldName(String fieldName, String userId);

    /** Operações pendentes do talhão pelo nome, com o id que o assistente usa para reagendar. */
    List<OperationAIPendingResponse> listPendingByFieldName(String fieldName, String userId);

    /** Agenda: todas as operações agendadas do usuário, em todos os talhões dele. */
    List<OperationResponseDetails> listScheduled(String userId);
}
