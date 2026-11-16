package com.safralogic.backend.modules.alert.domain.port;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import com.safralogic.backend.modules.alert.domain.model.OperationRef;

/** De onde o módulo lê as operações pendentes (de todos os usuários, porque quem pede é a rotina do sistema). */
public interface PendingOperationsPort {

    /** Pendentes com data entre as duas, inclusive. */
    List<OperationRef> findPendingBetween(LocalDate from, LocalDate until);

    /** Como acima, só as do usuário (filtro no banco): a conferência que roda quando ele abre o sino ou a lista. */
    List<OperationRef> findPendingBetween(String userId, LocalDate from, LocalDate until);

    /** Dentre os ids dados, só os que continuam pendentes. */
    List<OperationRef> findPendingByIds(Collection<Long> operationIds);
}
