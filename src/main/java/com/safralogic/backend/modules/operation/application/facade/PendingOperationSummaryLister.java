package com.safralogic.backend.modules.operation.application.facade;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import com.safralogic.backend.modules.operation.domain.dto.response.PendingOperationSummary;

/** Papel de quem lê as operações pendentes como resumo (hoje, o módulo de alertas); só lê. */
public interface PendingOperationSummaryLister {

    /** Rotina do sistema (alertas): pendentes de todos os usuários com data na janela, inclusive as pontas. */
    List<PendingOperationSummary> listPendingBetween(LocalDate from, LocalDate until);

    /** Alertas, na leitura: pendentes de um usuário com data na janela, inclusive as pontas. */
    List<PendingOperationSummary> listPendingBetween(String userId, LocalDate from, LocalDate until);

    /** Rotina do sistema (alertas): dentre os ids, os que continuam pendentes. */
    List<PendingOperationSummary> listPendingByIds(Collection<Long> operationIds);
}
