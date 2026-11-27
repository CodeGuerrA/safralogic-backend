package com.safralogic.backend.modules.operation.domain.port;

import java.util.List;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationResponseDetails;

/** Agenda do usuário: detalhes de todas as operações pendentes, as atrasadas inclusive. */
public interface ScheduledOperationListPort {

    List<OperationResponseDetails> listScheduledDetailsByUserId(String userId);
}
