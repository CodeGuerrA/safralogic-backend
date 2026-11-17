package com.safralogic.backend.modules.zarc.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.field.domain.dto.FieldSummary;
import com.safralogic.backend.modules.zarc.domain.dto.ActiveSeasonPlan;
import com.safralogic.backend.modules.zarc.domain.dto.FieldPlantingView;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingEvaluationStatus;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingWindowStatus;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow.CropWindows;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow.CycleWindow;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow.SoilSource;
import com.safralogic.backend.modules.zarc.domain.model.PlantingManagement;
import com.safralogic.backend.modules.zarc.domain.model.RiskLevel;
import com.safralogic.backend.modules.zarc.domain.model.SoilGroup;
import com.safralogic.backend.modules.zarc.domain.model.ZarcCrop;
import com.safralogic.backend.modules.zarc.domain.model.ZarcCyclePlan;
import com.safralogic.backend.modules.zarc.domain.model.ZarcFieldProfile;
import com.safralogic.backend.modules.zarc.domain.model.ZarcMunicipality;

@ExtendWith(MockitoExtension.class)
class GetFieldPlantingViewServiceTest {

    private static final LocalDate PLANNED = LocalDate.of(2026, 10, 15);

    @Mock
    private FieldZarcContextResolver contextResolver;
    @Mock
    private GetFieldPlantingWindowService windowService;

    private GetFieldPlantingViewService service() {
        return new GetFieldPlantingViewService(contextResolver, windowService);
    }

    private static FieldPlantingWindow window() {
        List<RiskLevel> risks = new ArrayList<>();
        for (int i = 1; i <= 36; i++) {
            risks.add(i == 29 ? RiskLevel.RISK_30 : RiskLevel.NONE);
        }
        return new FieldPlantingWindow(PlantingWindowStatus.AVAILABLE, "Soja",
                new ZarcMunicipality(3170206L, "Uberlândia", "MG"), SoilSource.LAB_REPORT,
                List.of(new CropWindows(ZarcCrop.SOYBEAN, "2026/2027", "Port", SoilGroup.AD3, 1, List.of(1, 2), true,
                        List.of(new CycleWindow(20, "Grupo I", risks)))),
                List.of(SoilGroup.AD3), PlantingManagement.SEQUEIRO, List.of(PlantingManagement.SEQUEIRO), null);
    }

    private FieldZarcContext context(Optional<ZarcFieldProfile> profile) {
        FieldZarcContext context = new FieldZarcContext(new FieldSummary(7L, 3L, "Soja"), profile);
        when(contextResolver.resolve(7L, "user-a")).thenReturn(context);
        return context;
    }

    @Test
    @DisplayName("Sem perfil salvo e sem safra com plano: perfil com os padrões (saved falso) e sem plano")
    void execute_semProfileESemPlan_retornaViewVazia() {
        FieldZarcContext context = context(Optional.empty());
        when(windowService.execute(context, "user-a", null, null, null)).thenReturn(window());
        when(contextResolver.activePlan(context)).thenReturn(Optional.empty());

        FieldPlantingView view = service().execute(7L, "user-a", null, null, null);

        assertFalse(view.profile().saved());
        assertEquals(PlantingManagement.SEQUEIRO, view.profile().management());
        assertTrue(view.plan().isEmpty());
    }

    @Test
    @DisplayName("Com perfil salvo e plano da safra ativa: devolve o perfil (saved) e o plano com o veredito da data prevista")
    void execute_comProfileEPlan_retornaOsDois() {
        FieldZarcContext context = context(Optional.of(new ZarcFieldProfile(PlantingManagement.SEQUEIRO, 2)));
        when(windowService.execute(context, "user-a", null, null, null)).thenReturn(window());
        when(contextResolver.activePlan(context))
                .thenReturn(Optional.of(new ActiveSeasonPlan(55L, new ZarcCyclePlan(20, PLANNED))));

        FieldPlantingView view = service().execute(7L, "user-a", null, null, null);

        assertTrue(view.profile().saved());
        assertEquals(2, view.profile().managementLevel());
        assertEquals(55L, view.plan().orElseThrow().cycleId());
        assertEquals(PlantingEvaluationStatus.IN_WINDOW, view.plan().orElseThrow().evaluation().status());
        assertEquals(30, view.plan().orElseThrow().evaluation().riskPercent());
    }

    @Test
    @DisplayName("Consulta com manejo pedido é simulação: o veredito do plano usa a janela do perfil, não a simulada")
    void execute_comSimulation_mantemOVerdictDoPlan() {
        FieldZarcContext context = context(Optional.empty());
        FieldPlantingWindow simulated = FieldPlantingWindow.without(PlantingWindowStatus.NO_WINDOW, "Soja", null,
                List.of(), PlantingManagement.IRRIGADO, List.of());
        when(windowService.execute(context, "user-a", null, PlantingManagement.IRRIGADO, null)).thenReturn(simulated);
        when(windowService.execute(context, "user-a", null, null, null)).thenReturn(window());
        when(contextResolver.activePlan(context))
                .thenReturn(Optional.of(new ActiveSeasonPlan(55L, new ZarcCyclePlan(20, PLANNED))));

        FieldPlantingView view = service().execute(7L, "user-a", null, PlantingManagement.IRRIGADO, null);

        assertEquals(PlantingWindowStatus.NO_WINDOW, view.window().status());
        assertEquals(PlantingEvaluationStatus.IN_WINDOW, view.plan().orElseThrow().evaluation().status());
    }
}
