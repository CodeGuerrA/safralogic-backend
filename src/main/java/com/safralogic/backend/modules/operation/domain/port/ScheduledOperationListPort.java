package com.safralogic.backend.modules.operation.domain.port;

import java.util.List;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationResponseDetails;

/** Agenda do usuário: detalhes das operações pendentes de hoje em diante. */
public interface ScheduledOperationListPort {

    List<OperationResponseDetails> listScheduledDetailsByUserId(String userId);
}
