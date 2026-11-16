package com.safralogic.backend.modules.operation.domain.port;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import com.safralogic.backend.modules.operation.domain.dto.response.OperationResponseDetails;
import com.safralogic.backend.modules.operation.domain.dto.response.PendingOperationSummary;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

public interface OperationListPort {
    PageResult<Operation> listByUserId(String userId, PageQuery pageQuery);

    PageResult<Operation> listByCycleId(Long cycleId, PageQuery pageQuery);

    /**
     * Operações ativas da safra ainda sem custo, da mais recente à mais antiga. A ordem é fixa (data, hora e id,
     * em ordem decrescente): o {@code sort} do pedido é ignorado para a página ser estável.
     *
     * @param coveredOperationIds as que já têm custo pela baixa do estoque: ficam fora mesmo com o custo nulo
     */
    PageResult<Operation> listWithoutCostByCycleId(Long cycleId, Collection<Long> coveredOperationIds,
            PageQuery pageQuery);

    List<OperationResponseDetails> listDetailsByFieldNameAndUserId(String fieldName, String userId);

    List<OperationResponseDetails> listScheduledDetailsByUserId(String userId);

    /** Pendentes de todos os usuários com data entre as duas (inclusive), da mais antiga para a mais nova. */
    List<PendingOperationSummary> listPendingSummariesBetween(LocalDate from, LocalDate until);

    /** Dentre os ids dados, só os que ainda estão pendentes (e ativos). */
    /** Como {@link #listPendingSummariesBetween(LocalDate, LocalDate)}, só as do usuário (filtro no banco). */
    List<PendingOperationSummary> listPendingSummariesBetween(String userId, LocalDate from, LocalDate until);

    List<PendingOperationSummary> listPendingSummariesByIds(Collection<Long> operationIds);
}
