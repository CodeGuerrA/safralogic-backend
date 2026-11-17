package com.safralogic.backend.modules.zarc.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.application.facade.WritableCycleReader;
import com.safralogic.backend.modules.cycle.domain.dto.CycleRef;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.zarc.application.exception.ZarcBusinessException;
import com.safralogic.backend.modules.zarc.domain.dto.PlantingEvaluation;
import com.safralogic.backend.modules.zarc.domain.dto.SavedPlan;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingEvaluationStatus;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingWindowStatus;
import com.safralogic.backend.modules.zarc.domain.model.ZarcCyclePlan;
import com.safralogic.backend.modules.zarc.domain.port.ZarcCyclePlanWriter;

@ExtendWith(MockitoExtension.class)
class SaveCyclePlantingPlanServiceTest {

    private static final LocalDate DATE = LocalDate.of(2026, 10, 15);

    @Mock
    private WritableCycleReader cycleLookup;
    @Mock
    private EvaluatePlantingService evaluateService;
    @Mock
    private ZarcCyclePlanWriter planPort;

    @InjectMocks
    private SaveCyclePlantingPlanService service;

    private static CycleRef cycle() {
        return new CycleRef(55L, 7L);
    }

    private static PlantingEvaluation verdict(PlantingEvaluationStatus status) {
        return new PlantingEvaluation(status, DATE, 29, status == PlantingEvaluationStatus.IN_WINDOW ? 30 : 0,
                "Port.398_de_11-11-2026", "2026/2027", 20, "SEQUEIRO", 1, true, null);
    }

    @Test
    @DisplayName("Safra de outra conta: o 404 sobe e nem a janela é lida nem o plano é gravado")
    void execute_cycleOfOtherOwner_lancaNotFoundESemLerNada() {
        when(cycleLookup.requireWritableCycle(55L, "user-b")).thenThrow(
                new CycleNotFoundException(CycleErrorCode.CYCLE_NOT_FOUND, "Ciclo não encontrado: id=55", 55L));

        assertThrows(CycleNotFoundException.class, () -> service.execute(55L, "user-b", 20, DATE));
        verifyNoInteractions(evaluateService, planPort);
    }

    @Test
    @DisplayName("Safra encerrada (só leitura): 422 e nada é gravado")
    void execute_completedCycle_recusaOPlan() {
        when(cycleLookup.requireWritableCycle(55L, "user-a")).thenThrow(
                new CycleBusinessException(CycleErrorCode.CYCLE_READ_ONLY, "Safra encerrada"));

        CycleBusinessException refusal = assertThrows(CycleBusinessException.class,
                () -> service.execute(55L, "user-a", 20, DATE));

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, refusal.getHttpStatus());
        verifyNoInteractions(evaluateService, planPort);
    }

    @Test
    @DisplayName("Grupo que não existe na janela do talhão: 422 zarc.cultivar-cycle-not-in-window, nada gravado")
    void execute_cultivarCycleForaDaWindow_lancaBusinessException() {
        when(cycleLookup.requireWritableCycle(55L, "user-a")).thenReturn(cycle());
        when(evaluateService.execute(7L, "user-a", DATE, 26)).thenReturn(
                PlantingEvaluation.unavailable(DATE, PlantingWindowStatus.CYCLE_NOT_IN_WINDOW, "SEQUEIRO", 26));

        ZarcBusinessException refusal = assertThrows(ZarcBusinessException.class,
                () -> service.execute(55L, "user-a", 26, DATE));

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, refusal.getHttpStatus());
        assertEquals("zarc.cultivar-cycle-not-in-window", refusal.getErrorCode());
        verify(planPort, never()).save(any(), any(), any());
    }

    @Test
    @DisplayName("Janela indisponível (sem município, laudo, cultura sem ZARC): 422 zarc.window-unavailable com o status")
    void execute_windowUnavailable_lancaBusinessExceptionComStatus() {
        when(cycleLookup.requireWritableCycle(55L, "user-a")).thenReturn(cycle());
        when(evaluateService.execute(7L, "user-a", DATE, 20)).thenReturn(
                PlantingEvaluation.unavailable(DATE, PlantingWindowStatus.SOIL_DATA_MISSING, "SEQUEIRO", 20));

        ZarcBusinessException refusal = assertThrows(ZarcBusinessException.class,
                () -> service.execute(55L, "user-a", 20, DATE));

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, refusal.getHttpStatus());
        assertEquals("zarc.window-unavailable", refusal.getErrorCode());
        assertEquals("SOIL_DATA_MISSING", refusal.getPublicCode());
        verify(planPort, never()).save(any(), any(), any());
    }

    @Test
    @DisplayName("Data fora da janela NÃO bloqueia: grava o plano e devolve OUT_OF_WINDOW")
    void execute_dateForaDaWindow_gravaEInformaOutOfWindow() {
        when(cycleLookup.requireWritableCycle(55L, "user-a")).thenReturn(cycle());
        when(evaluateService.execute(7L, "user-a", DATE, 20)).thenReturn(verdict(PlantingEvaluationStatus.OUT_OF_WINDOW));

        SavedPlan saved = service.execute(55L, "user-a", 20, DATE);

        verify(planPort).save(55L, new ZarcCyclePlan(20, DATE), "user-a");
        assertEquals(PlantingEvaluationStatus.OUT_OF_WINDOW, saved.evaluation().status());
        assertEquals(new ZarcCyclePlan(20, DATE), saved.plan());
    }

    @Test
    @DisplayName("Repetir o mesmo PUT regrava o mesmo plano (idempotente) com o mesmo veredito")
    void execute_samePlanTwice_mantemOMesmoEstado() {
        when(cycleLookup.requireWritableCycle(55L, "user-a")).thenReturn(cycle());
        when(evaluateService.execute(7L, "user-a", DATE, 20)).thenReturn(verdict(PlantingEvaluationStatus.IN_WINDOW));

        SavedPlan first = service.execute(55L, "user-a", 20, DATE);
        SavedPlan second = service.execute(55L, "user-a", 20, DATE);

        assertEquals(first, second);
        verify(planPort, times(2)).save(55L, new ZarcCyclePlan(20, DATE), "user-a");
    }
}
