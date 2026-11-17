package com.safralogic.backend.modules.cycle.application.facade;

import java.util.Optional;

import com.safralogic.backend.modules.cycle.domain.dto.CycleRef;

/** Papel de quem já leu o talhão do usuário (pela facade de talhão, que conferiu o dono) e quer a safra em andamento dele. */
public interface FieldActiveCycleReader {

    /** A safra em andamento do talhão, se houver. Não confere o dono de novo: o id recebido já veio de um talhão conferido. */
    Optional<CycleRef> findActiveCycleOf(Long ownedFieldId);
}
