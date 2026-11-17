package com.safralogic.backend.modules.operation.domain.port;

/** Papel de quem confere se a safra ainda tem operação pendente (o encerramento da safra recusa se tiver). */
public interface CyclePendingOperationsChecker {

    boolean existsPendingByCycleId(Long cycleId);
}
