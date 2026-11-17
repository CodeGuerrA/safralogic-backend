package com.safralogic.backend.modules.zarc.application.facade;

import java.time.LocalDate;

import com.safralogic.backend.modules.zarc.domain.dto.SavedPlan;

/** Papel de quem grava o plano de plantio da safra (hoje, o controlador da tela); confere o dono da safra (404). */
public interface CyclePlanWriter {

    /**
     * Grava o grupo de cultivar e a data prevista e devolve o veredito do ZARC. Safra encerrada ou janela sem o grupo:
     * recusa (422). Data fora da janela não recusa.
     */
    SavedPlan savePlan(Long cycleId, String userId, int cultivarCycleCode, LocalDate plannedPlantingDate);
}
