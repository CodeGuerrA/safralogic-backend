package com.safralogic.backend.modules.zarc.application.facade;

import java.time.LocalDate;
import java.util.Optional;

import com.safralogic.backend.modules.zarc.domain.dto.ZarcSeasonPlan;

/** Papel de quem só precisa ler o plano de plantio de uma safra com o veredito do ZARC (hoje, o relatório). */
public interface SeasonPlanLookup {

    /**
     * O plano da safra, avaliado na data do plantio lançado ({@code launchedPlantingDate}) quando há, e na data
     * prevista quando não há. Vazio se a safra não tem plano. Confere o dono da safra (404 se for de outra conta).
     */
    Optional<ZarcSeasonPlan> findSeasonPlan(Long cycleId, String userId, LocalDate launchedPlantingDate);
}
