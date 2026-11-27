package com.safralogic.backend.modules.zarc.application.facade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.application.facade.OwnedCycleReader;
import com.safralogic.backend.modules.cycle.domain.dto.CycleRef;
import com.safralogic.backend.modules.field.domain.dto.FieldSummary;
import com.safralogic.backend.modules.zarc.domain.dto.ActiveSeasonPlan;
import com.safralogic.backend.modules.zarc.application.service.EvaluatePlantingService;
import com.safralogic.backend.modules.zarc.application.service.FieldZarcContext;
import com.safralogic.backend.modules.zarc.application.service.FieldZarcContextResolver;
import com.safralogic.backend.modules.zarc.domain.dto.PlantingEvaluation;
import com.safralogic.backend.modules.zarc.domain.dto.ZarcSeasonPlan;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingEvaluationStatus;
import com.safralogic.backend.modules.zarc.domain.model.ZarcCyclePlan;
import com.safralogic.backend.modules.zarc.domain.port.ZarcCyclePlanReader;

@ExtendWith(MockitoExtension.class)
class ZarcPlantingFacadeTest {

    private static final LocalDate PLANNED = LocalDate.of(2026, 10, 15);
    private static final LocalDate LAUNCHED = LocalDate.of(2026, 11, 25);

    @Mock
    private FieldZarcContextResolver contextResolver;
    @Mock
    private EvaluatePlantingService evaluateService;
    @Mock
    private OwnedCycleReader cycleLookup;
    @Mock
    private ZarcCyclePlanReader planPort;
    @Mock
    private com.safralogic.backend.modules.zarc.application.service.GetFieldPlantingWindowService windowService;

    @InjectMocks
    private ZarcPlantingFacade facade;

    private static PlantingEvaluation verdict(LocalDate date) {
        return new PlantingEvaluation(PlantingEvaluationStatus.IN_WINDOW, date, 29, 30, "Port", "2026/2027", 20,
                "SEQUEIRO", 1, false, null);
    }

    @Test
    @DisplayName("Sem safra ativa com plano: PLAN_MISSING e a janela nem é montada")
    void evaluate_semPlan_retornaPlanMissing() {
        when(contextResolver.activePlan(any())).thenReturn(Optional.empty());

        PlantingEvaluation result = facade.evaluate(7L, "user-a", PLANNED);

        assertEquals(PlantingEvaluationStatus.PLAN_MISSING, result.status());
        assertEquals(PLANNED, result.date());
        verifyNoInteractions(evaluateService);
    }

    @Test
    @DisplayName("Com plano na safra ativa: avalia a data pedida com o grupo do plano")
    void evaluate_comPlan_usaOCultivarCycleCodeDoPlan() {
        FieldZarcContext context = new FieldZarcContext(new FieldSummary(7L, 3L, "Soja"), Optional.empty());
        when(contextResolver.resolve(7L, "user-a")).thenReturn(context);
        when(contextResolver.activePlan(context))
                .thenReturn(Optional.of(new ActiveSeasonPlan(55L, new ZarcCyclePlan(22, PLANNED))));
        when(evaluateService.execute(context, "user-a", LAUNCHED, 22)).thenReturn(verdict(LAUNCHED));

        assertEquals(verdict(LAUNCHED), facade.evaluate(7L, "user-a", LAUNCHED));
        verify(contextResolver, times(1)).resolve(7L, "user-a");
    }

    @Test
    @DisplayName("Plano da safra para o relatório: avalia o plantio lançado quando há, o previsto quando não há")
    void findSeasonPlan_comOuSemLaunchedDate_avaliaALancadaSenaoAPlanned() {
        when(cycleLookup.findOwnedCycle(55L, "user-a")).thenReturn(new CycleRef(55L, 7L));
        when(planPort.findByCycleId(55L)).thenReturn(Optional.of(new ZarcCyclePlan(20, PLANNED)));
        when(evaluateService.execute(7L, "user-a", LAUNCHED, 20)).thenReturn(verdict(LAUNCHED));
        when(evaluateService.execute(7L, "user-a", PLANNED, 20)).thenReturn(verdict(PLANNED));

        ZarcSeasonPlan withLaunch = facade.findSeasonPlan(55L, "user-a", LAUNCHED).orElseThrow();
        ZarcSeasonPlan withoutLaunch = facade.findSeasonPlan(55L, "user-a", null).orElseThrow();

        assertEquals(LAUNCHED, withLaunch.evaluation().date());
        assertEquals(PLANNED, withoutLaunch.evaluation().date());
        assertEquals("Grupo I", withLaunch.cultivarCycleLabel());
        assertEquals(PLANNED, withLaunch.plannedPlantingDate());
    }

    @Test
    @DisplayName("Safra sem plano: vazio")
    void findSeasonPlan_semPlan_retornaVazio() {
        when(cycleLookup.findOwnedCycle(55L, "user-a")).thenReturn(new CycleRef(55L, 7L));
        when(planPort.findByCycleId(55L)).thenReturn(Optional.empty());

        assertTrue(facade.findSeasonPlan(55L, "user-a", null).isEmpty());
    }

    @Test
    @DisplayName("summarize de talhão de outra conta: o contexto recusa e a tábua nem é consultada")
    void summarize_talhaoDeOutraConta_naoConsultaATabua() {
        when(contextResolver.resolve(3L, "kc-outro")).thenThrow(new IllegalStateException("não é o dono"));

        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
                () -> facade.summarize(3L, "kc-outro"));
        verifyNoInteractions(windowService);
    }

    @Test
    @DisplayName("summarize do dono: lê a janela do perfil salvo, sem simulação, e devolve o resumo")
    void summarize_doDono_leAJanelaDoPerfilSalvo() {
        FieldZarcContext context = new FieldZarcContext(
                new FieldSummary(3L, 1L, "Soja"), Optional.empty());
        when(contextResolver.resolve(3L, "kc-dono")).thenReturn(context);
        when(windowService.execute(context, "kc-dono", null, null, null)).thenReturn(
                com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow.without(
                        com.safralogic.backend.modules.zarc.domain.enums.PlantingWindowStatus.CROP_NOT_SET, null, null,
                        java.util.List.of()));

        assertEquals(com.safralogic.backend.modules.zarc.domain.enums.PlantingWindowStatus.CROP_NOT_SET,
                facade.summarize(3L, "kc-dono").status());
    }
}
