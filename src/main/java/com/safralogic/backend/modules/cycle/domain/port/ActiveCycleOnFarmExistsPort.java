package com.safralogic.backend.modules.cycle.domain.port;

/** Trava da exclusão: há safra em andamento em a fazenda? Não confere dono: quem chama já conferiu a posse do que está excluindo. */
public interface ActiveCycleOnFarmExistsPort {

    boolean existsActiveByFarmId(Long farmId);
}
