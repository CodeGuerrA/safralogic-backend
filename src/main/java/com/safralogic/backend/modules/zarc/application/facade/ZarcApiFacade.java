package com.safralogic.backend.modules.zarc.application.facade;

import java.time.LocalDate;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.zarc.application.service.EvaluatePlantingService;
import com.safralogic.backend.modules.zarc.application.service.GetFieldPlantingViewService;
import com.safralogic.backend.modules.zarc.application.service.SaveCyclePlantingPlanService;
import com.safralogic.backend.modules.zarc.application.service.SaveFieldZarcProfileService;
import com.safralogic.backend.modules.zarc.domain.dto.FieldPlantingView;
import com.safralogic.backend.modules.zarc.domain.dto.PlantingEvaluation;
import com.safralogic.backend.modules.zarc.domain.dto.SavedPlan;
import com.safralogic.backend.modules.zarc.domain.model.PlantingManagement;
import com.safralogic.backend.modules.zarc.domain.model.SoilGroup;
import com.safralogic.backend.modules.zarc.domain.model.ZarcFieldProfile;

import lombok.RequiredArgsConstructor;

/**
 * A porta do ZARC para a própria tela (os controladores): ler a janela do talhão, gravar o perfil e gravar o plano da
 * safra. Cada controlador recebe só o papel que usa ({@link FieldPlantingReader}, {@link FieldProfileWriter},
 * {@link CyclePlanWriter}); a fachada só delega aos serviços, que conferem o dono.
 */
@Component
@RequiredArgsConstructor
public class ZarcApiFacade implements FieldPlantingReader, FieldProfileWriter, CyclePlanWriter {

    private final GetFieldPlantingViewService viewService;
    private final EvaluatePlantingService evaluateService;
    private final SaveFieldZarcProfileService profileService;
    private final SaveCyclePlantingPlanService planService;

    @Override
    public FieldPlantingView view(Long fieldId, String userId, SoilGroup informedSoil, PlantingManagement management,
            Integer managementLevel) {
        return viewService.execute(fieldId, userId, informedSoil, management, managementLevel);
    }

    @Override
    public PlantingEvaluation evaluate(Long fieldId, String userId, LocalDate date, int cultivarCycleCode) {
        return evaluateService.execute(fieldId, userId, date, cultivarCycleCode);
    }

    @Override
    public ZarcFieldProfile saveProfile(Long fieldId, String userId, ZarcFieldProfile profile) {
        return profileService.execute(fieldId, userId, profile);
    }

    @Override
    public SavedPlan savePlan(Long cycleId, String userId, int cultivarCycleCode, LocalDate plannedPlantingDate) {
        return planService.execute(cycleId, userId, cultivarCycleCode, plannedPlantingDate);
    }
}
