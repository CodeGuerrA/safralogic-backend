package com.safralogic.backend.modules.zarc.application.facade;

import java.time.LocalDate;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.cycle.application.facade.OwnedCycleReader;
import com.safralogic.backend.modules.cycle.domain.dto.CycleRef;
import com.safralogic.backend.modules.zarc.application.service.EvaluatePlantingService;
import com.safralogic.backend.modules.zarc.application.service.FieldZarcContext;
import com.safralogic.backend.modules.zarc.application.service.FieldZarcContextResolver;
import com.safralogic.backend.modules.zarc.application.service.GetFieldPlantingWindowService;
import com.safralogic.backend.modules.zarc.domain.dto.PlantingEvaluation;
import com.safralogic.backend.modules.zarc.domain.dto.PlantingWindowSummary;
import com.safralogic.backend.modules.zarc.domain.dto.ZarcSeasonPlan;
import com.safralogic.backend.modules.zarc.domain.model.CultivarCycle;
import com.safralogic.backend.modules.zarc.domain.port.ZarcCyclePlanReader;

import lombok.RequiredArgsConstructor;

/**
 * A porta do ZARC para os outros módulos: avaliar uma data de plantio e ler o plano da safra. Cada cliente recebe só
 * o papel que usa ({@link PlantingEvaluator}, {@link SeasonPlanLookup}). Só lê: o plano é gravado pelo endpoint.
 */
@Component
@RequiredArgsConstructor
public class ZarcPlantingFacade implements PlantingEvaluator, SeasonPlanLookup, PlantingWindowReader {

    private final FieldZarcContextResolver contextResolver;
    private final EvaluatePlantingService evaluateService;
    private final OwnedCycleReader cycleReader;
    private final ZarcCyclePlanReader planReader;
    private final GetFieldPlantingWindowService windowService;

    /**
     * Transação própria, separada da de quem chama (a operação de plantio): uma leitura do ZARC que falha dentro de
     * uma transação que participa da externa a marcaria como "só desfazer", e a gravação da operação seria perdida
     * (UnexpectedRollbackException). Com REQUIRES_NEW a falha desfaz só esta leitura e sobe para o chamador, que a
     * trata. Quem trava a operação (editar,
     * remarcar, finalizar) avalia ANTES de abrir a transação, então não segura duas conexões do pool; o custo da
     * segunda conexão só existe para quem chamar de dentro de uma transação aberta.
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public PlantingEvaluation evaluate(Long fieldId, String userId, LocalDate date) {
        FieldZarcContext context = contextResolver.resolve(fieldId, userId);
        return contextResolver.activePlan(context)
                .map(active -> evaluateService.execute(context, userId, date, active.plan().cultivarCycleCode()))
                .orElseGet(() -> PlantingEvaluation.planMissing(date));
    }

    @Override
    @Transactional(readOnly = true)
    public PlantingWindowSummary summarize(Long fieldId, String userId) {
        // O contexto confere o dono do talhão (404 para o de outra conta) antes de qualquer consulta da tábua.
        FieldZarcContext context = contextResolver.resolve(fieldId, userId);
        return PlantingWindowSummary.of(windowService.execute(context, userId, null, null, null));
    }

    @Override
    public Optional<ZarcSeasonPlan> findSeasonPlan(Long cycleId, String userId, LocalDate launchedPlantingDate) {
        CycleRef cycle = cycleReader.findOwnedCycle(cycleId, userId);
        return planReader.findByCycleId(cycleId).map(plan -> {
            LocalDate evaluatedOn = launchedPlantingDate != null ? launchedPlantingDate : plan.plannedPlantingDate();
            return new ZarcSeasonPlan(plan.cultivarCycleCode(), CultivarCycle.label(plan.cultivarCycleCode()),
                    plan.plannedPlantingDate(),
                    evaluateService.execute(cycle.fieldId(), userId, evaluatedOn, plan.cultivarCycleCode()));
        });
    }
}
