package com.safralogic.backend.modules.operation.domain.port;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import com.safralogic.backend.modules.operation.domain.dto.response.PendingOperationSummary;

/** Resumos das operações pendentes, para os alertas. */
public interface PendingOperationSummaryListPort {

    /** Pendentes de todos os usuários com data entre as duas (inclusive), da mais antiga para a mais nova. */
    List<PendingOperationSummary> listPendingSummariesBetween(LocalDate from, LocalDate until);

    /** Como {@link #listPendingSummariesBetween(LocalDate, LocalDate)}, só as do usuário (filtro no banco). */
    List<PendingOperationSummary> listPendingSummariesBetween(String userId, LocalDate from, LocalDate until);

    /** Dentre os ids dados, só os que ainda estão pendentes (e ativos). */
    List<PendingOperationSummary> listPendingSummariesByIds(Collection<Long> operationIds);
}
