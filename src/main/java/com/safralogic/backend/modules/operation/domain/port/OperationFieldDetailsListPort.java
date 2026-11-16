package com.safralogic.backend.modules.operation.domain.port;

import java.util.List;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationResponseDetails;

/** Detalhes das operações de um usuário nos talhões que casam com o nome. */
public interface OperationFieldDetailsListPort {

    List<OperationResponseDetails> listDetailsByFieldNameAndUserId(String fieldName, String userId);
}
