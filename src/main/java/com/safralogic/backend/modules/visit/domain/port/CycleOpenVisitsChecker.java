package com.safralogic.backend.modules.visit.domain.port;

/** Papel de quem confere se a safra ainda tem visita técnica em aberto (o encerramento da safra recusa se tiver). */
public interface CycleOpenVisitsChecker {

    boolean existsOpenByCycleId(Long cycleId);
}
