package com.safralogic.backend.modules.zarc.application.service;

import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.cycle.application.facade.WritableCycleReader;
import com.safralogic.backend.modules.cycle.domain.dto.CycleRef;
import com.safralogic.backend.modules.zarc.application.exception.ZarcBusinessException;
import com.safralogic.backend.modules.zarc.domain.dto.PlantingEvaluation;
import com.safralogic.backend.modules.zarc.domain.dto.SavedPlan;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingEvaluationStatus;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingWindowStatus;
import com.safralogic.backend.modules.zarc.domain.enums.ZarcErrorCode;
import com.safralogic.backend.modules.zarc.domain.model.ZarcCyclePlan;
import com.safralogic.backend.modules.zarc.domain.port.ZarcCyclePlanWriter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Grava o plano de plantio da safra: o grupo de ciclo da cultivar e a data prevista. A ordem é a do vazamento: dono
 * da safra (404) e safra em andamento (422) primeiro; depois a janela do talhão (422 se indisponível ou sem o grupo).
 * Data fora da janela NÃO recusa: grava e devolve OUT_OF_WINDOW, e o técnico confirma na tela.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SaveCyclePlantingPlanService {

    private final WritableCycleReader cycleReader;
    private final EvaluatePlantingService evaluateService;
    private final ZarcCyclePlanWriter planWriter;

    @Transactional
    public SavedPlan execute(Long cycleId, String userId, int cultivarCycleCode, LocalDate plannedPlantingDate) {
        CycleRef cycle = cycleReader.requireWritableCycle(cycleId, userId);
        PlantingEvaluation evaluation = evaluateService.execute(cycle.fieldId(), userId, plannedPlantingDate,
                cultivarCycleCode);
        if (evaluation.status() == PlantingEvaluationStatus.UNAVAILABLE) {
            throw rejection(evaluation);
        }
        ZarcCyclePlan plan = new ZarcCyclePlan(cultivarCycleCode, plannedPlantingDate);
        planWriter.save(cycleId, plan, userId);
        log.info("context=SaveCyclePlantingPlanService, action=execute, cycleId={}, cultivarCycleCode={}, status={}",
                cycleId, cultivarCycleCode, evaluation.status());
        return new SavedPlan(plan, evaluation);
    }

    private static ZarcBusinessException rejection(PlantingEvaluation evaluation) {
        if (evaluation.reason() == PlantingWindowStatus.CYCLE_NOT_IN_WINDOW) {
            return new ZarcBusinessException(ZarcErrorCode.CULTIVAR_CYCLE_NOT_IN_WINDOW,
                    "A janela do talhão não tem o grupo de cultivar " + evaluation.cultivarCycleCode(),
                    evaluation.reason().name());
        }
        return new ZarcBusinessException(ZarcErrorCode.WINDOW_UNAVAILABLE,
                "Janela do ZARC indisponível: " + evaluation.reason(), evaluation.reason().name());
    }
}
