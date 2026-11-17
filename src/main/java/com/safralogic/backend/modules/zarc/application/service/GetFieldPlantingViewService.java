package com.safralogic.backend.modules.zarc.application.service;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.zarc.domain.dto.ActiveSeasonPlan;
import com.safralogic.backend.modules.zarc.domain.dto.AppliedProfile;
import com.safralogic.backend.modules.zarc.domain.dto.FieldPlantingView;
import com.safralogic.backend.modules.zarc.domain.dto.SeasonPlanView;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow;
import com.safralogic.backend.modules.zarc.domain.model.PlantingManagement;
import com.safralogic.backend.modules.zarc.domain.model.SoilGroup;
import com.safralogic.backend.modules.zarc.domain.model.ZarcCyclePlan;
import com.safralogic.backend.modules.zarc.domain.model.ZarcFieldProfile;

import lombok.RequiredArgsConstructor;

/**
 * O que a tela do ZARC mostra de um talhão: a janela, o perfil aplicado (e se ele está salvo) e, havendo safra em
 * andamento com plano, o plano com o veredito do ZARC sobre a data prevista. Lê o talhão uma vez e repassa o contexto.
 */
@Service
@RequiredArgsConstructor
public class GetFieldPlantingViewService {

    private final FieldZarcContextResolver contextResolver;
    private final GetFieldPlantingWindowService windowService;

    @Transactional(readOnly = true)
    public FieldPlantingView execute(Long fieldId, String userId, SoilGroup informedSoil, PlantingManagement management,
            Integer managementLevel) {
        FieldZarcContext context = contextResolver.resolve(fieldId, userId);
        FieldPlantingWindow window = windowService.execute(context, userId, informedSoil, management, managementLevel);
        // O plano vale para a janela do talhão como ele está salvo; solo, manejo ou NM pedidos na consulta são só
        // uma simulação da tela e não mudam o veredito do plano.
        boolean simulated = informedSoil != null || management != null || managementLevel != null;
        Optional<ActiveSeasonPlan> activePlan = contextResolver.activePlan(context);
        FieldPlantingWindow planWindow = simulated && activePlan.isPresent()
                ? windowService.execute(context, userId, null, null, null)
                : window;
        return new FieldPlantingView(window, appliedProfile(context, window),
                activePlan.map(active -> seasonPlan(active, planWindow)));
    }

    /** Perfil salvo quando existe; sem ele, o que a janela aplicou (sequeiro, NM assumido). */
    private static AppliedProfile appliedProfile(FieldZarcContext context, FieldPlantingWindow window) {
        Optional<ZarcFieldProfile> saved = context.savedProfile();
        if (saved.isPresent()) {
            return new AppliedProfile(saved.get().management(), saved.get().managementLevel(),
                    saved.get().soilGroup(), true);
        }
        return new AppliedProfile(window.management() == null ? PlantingManagement.SEQUEIRO : window.management(), null,
                false);
    }

    private static SeasonPlanView seasonPlan(ActiveSeasonPlan active, FieldPlantingWindow window) {
        ZarcCyclePlan plan = active.plan();
        return new SeasonPlanView(active.cycleId(), plan,
                window.evaluate(plan.plannedPlantingDate(), plan.cultivarCycleCode()));
    }
}
