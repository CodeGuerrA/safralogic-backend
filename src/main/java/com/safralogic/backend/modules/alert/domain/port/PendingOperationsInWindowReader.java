package com.safralogic.backend.modules.alert.domain.port;

import java.time.LocalDate;
import java.util.List;

import com.safralogic.backend.modules.alert.domain.model.OperationRef;

/** Papel de quem procura operações pendentes numa janela de datas (a geração de alertas). */
public interface PendingOperationsInWindowReader {

    /** Pendentes com data entre as duas, inclusive (de todos os usuários: quem pede é a rotina do sistema). */
    List<OperationRef> findPendingBetween(LocalDate from, LocalDate until);

    /** Como acima, só as do usuário (filtro no banco): a conferência que roda quando ele abre o sino ou a lista. */
    List<OperationRef> findPendingBetween(String userId, LocalDate from, LocalDate until);
}
