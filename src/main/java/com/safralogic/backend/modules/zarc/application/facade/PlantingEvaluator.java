package com.safralogic.backend.modules.zarc.application.facade;

import java.time.LocalDate;

import com.safralogic.backend.modules.zarc.domain.dto.PlantingEvaluation;

/** Papel de quem só quer o veredito do ZARC sobre uma data de plantio num talhão (hoje, a operação de plantio). */
public interface PlantingEvaluator {

    /**
     * Avalia a data com o grupo de cultivar do plano da safra em andamento do talhão; sem safra ativa ou sem plano,
     * PLAN_MISSING. Confere o dono do talhão (404 para o de outra conta).
     */
    PlantingEvaluation evaluate(Long fieldId, String userId, LocalDate date);
}
