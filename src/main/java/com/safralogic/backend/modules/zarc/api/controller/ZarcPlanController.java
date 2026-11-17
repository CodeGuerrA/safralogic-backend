package com.safralogic.backend.modules.zarc.api.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.safralogic.backend.modules.zarc.api.dto.request.PlantingPlanRequest;
import com.safralogic.backend.modules.zarc.api.dto.response.PlantingPlanResponse;
import com.safralogic.backend.modules.zarc.application.facade.CyclePlanWriter;
import com.safralogic.backend.modules.zarc.domain.dto.SavedPlan;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/api/v1/cycles/{cycleId}/planting-plan")
@RequiredArgsConstructor
@Tag(name = "ZARC", description = "Zoneamento Agrícola de Risco Climático: janela de plantio do talhão")
public class ZarcPlanController {

    private final CyclePlanWriter planWriter;

    @PutMapping
    @Operation(summary = "Planeja o plantio da safra com a janela do ZARC do talhão", description = """
            Grava o grupo de ciclo da cultivar (cultivarCycleCode, um dos que a janela do talhão mostra) e a data prevista
            do plantio (plannedPlantingDate, yyyy-MM-dd), e devolve o veredito do ZARC sobre a data: evaluation.status
            IN_WINDOW ou OUT_OF_WINDOW. Data fora da janela NÃO bloqueia: o plano é gravado e o técnico confirma na tela.
            Idempotente. Safra de outra conta: 404. Safra encerrada (só leitura): 422. Grupo que não existe na janela do
            talhão para a cultura da safra: 422 zarc.cultivar-cycle-not-in-window. Janela indisponível (sem município, sem
            laudo, cultura sem ZARC...): 422 zarc.window-unavailable, com o motivo (PlantingWindowStatus) no campo code da resposta.
            """)
    public ResponseEntity<PlantingPlanResponse> savePlan(
            @PathVariable Long cycleId,
            @Valid @RequestBody PlantingPlanRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        log.info("context=savePlantingPlan, cycleId={}", cycleId);
        SavedPlan saved = planWriter.savePlan(cycleId, jwt.getSubject(), request.cultivarCycleCode(),
                request.plannedPlantingDate());
        return ResponseEntity.ok(PlantingPlanResponse.from(cycleId, saved.plan(), saved.evaluation()));
    }
}
