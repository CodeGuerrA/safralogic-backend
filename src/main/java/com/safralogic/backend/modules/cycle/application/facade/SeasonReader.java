package com.safralogic.backend.modules.cycle.application.facade;

import java.util.Optional;

import com.safralogic.backend.modules.cycle.domain.dto.SeasonView;

/** Papel de quem lê a safra de um talhão do usuário (hoje, o assistente); confere o dono em cada chamada (404 para o de outra conta). */
public interface SeasonReader {

    /** A safra em andamento do talhão, se houver; confere o dono do talhão. */
    Optional<SeasonView> findActiveSeason(Long fieldId, String userId);

    /** A safra pelo id; a de outra conta responde igual à que não existe. */
    SeasonView findSeason(Long cycleId, String userId);
}
