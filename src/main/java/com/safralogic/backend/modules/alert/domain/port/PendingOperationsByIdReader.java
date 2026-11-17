package com.safralogic.backend.modules.alert.domain.port;

import java.util.Collection;
import java.util.List;

import com.safralogic.backend.modules.alert.domain.model.OperationRef;

/** Papel de quem confere, pelo id, se as operações de alertas abertos continuam pendentes (a reconciliação). */
public interface PendingOperationsByIdReader {

    /** Dentre os ids dados, só os que continuam pendentes. */
    List<OperationRef> findPendingByIds(Collection<Long> operationIds);
}
