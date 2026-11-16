package com.safralogic.backend.modules.cycle.domain.port;

/** Trava da exclusão: há safra em andamento em o talhão? Não confere dono: quem chama já conferiu a posse do que está excluindo. */
public interface ActiveCycleOnFieldExistsPort {

    boolean existsActiveByFieldId(Long fieldId);
}
