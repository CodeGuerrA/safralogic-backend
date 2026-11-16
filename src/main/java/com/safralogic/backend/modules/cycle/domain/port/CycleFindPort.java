package com.safralogic.backend.modules.cycle.domain.port;

/**
 * Todos os papéis de leitura da safra num só plugue, para o adaptador. Quem consome recebe o papel que usa
 * (ActiveCycleFindPort, CycleByIdFindPort etc.), não esta composição.
 */
public interface CycleFindPort extends ActiveCycleFindPort, CycleByIdFindPort, CycleReplayFindPort,
        ActiveCycleOnFarmExistsPort, ActiveCycleOnFieldExistsPort, ActiveCycleOnProducerExistsPort {
}
