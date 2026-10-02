package com.safralogic.backend.modules.agrocalculator.api.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.safralogic.backend.modules.agrocalculator.api.dto.request.FertilizationRequestBody;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.FertilizationResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.SoilInterpretationResponse;
import com.safralogic.backend.modules.agrocalculator.application.service.InterpretSoilLayerService;
import com.safralogic.backend.modules.agrocalculator.application.service.RecommendFertilizationService;
import com.safralogic.backend.modules.agrocalculator.domain.model.CropHistoryEntry;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/soil-analyses")
@RequiredArgsConstructor
@Tag(name = "Agro Calculations", description = "Calculadora agronômica a partir dos dados da análise de solo")
public class SoilInterpretationController {

    private final InterpretSoilLayerService interpretService;
    private final RecommendFertilizationService fertilizationService;

    @GetMapping("/{id}/layers/{layerId}/interpretation")
    @Operation(summary = "Classes de interpretação de uma camada do laudo", description = """
            Ca, Mg, K, V% e m% da camada classificados pelo manual da região da fazenda: Cerrado (Sousa &
            Lobato, 2004), MG (5ª Aproximação), SP (Boletim 100, 1996) e RS/SC (Manual 2016). Sem tabela
            para a região, para a camada ou para a cultura, o atributo volta NOT_AVAILABLE com o motivo;
            as premissas (extrator do K, profundidade não informada) vêm escritas ao lado da classe.
            """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Classes da camada"),
            @ApiResponse(responseCode = "404", description = "Laudo ou camada não encontrados para este usuário")
    })
    public ResponseEntity<SoilInterpretationResponse> interpret(@PathVariable Long id, @PathVariable Long layerId,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(SoilInterpretationResponse.from(interpretService.interpret(id, layerId,
                jwt.getSubject())));
    }

    @PostMapping("/{id}/layers/{layerId}/fertilization")
    @Operation(summary = "Adubação de soja ou milho de uma camada do laudo", description = """
            Doses de N, P2O5, K2O e S pelo manual da região da fazenda, a partir das classes de P e K da
            camada e da produtividade esperada. Cultura do talhão da amostra. O que falta para uma dose
            (classe, cultura antecedente, faixa de produtividade da tabela) volta sem valor e com o motivo.
            """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Adubação da camada"),
            @ApiResponse(responseCode = "400", description = "Produtividade ausente ou fora do plausível"),
            @ApiResponse(responseCode = "404", description = "Laudo ou camada não encontrados para este usuário")
    })
    public ResponseEntity<FertilizationResponse> fertilization(@PathVariable Long id, @PathVariable Long layerId,
            @Valid @RequestBody FertilizationRequestBody body, @AuthenticationPrincipal Jwt jwt) {
        List<CropHistoryEntry> history = body.cropHistory() == null ? List.of()
                : body.cropHistory().stream()
                        .map(item -> new CropHistoryEntry(item.type(), item.sacksPerHectare(), item.yearsAgo()))
                        .toList();
        return ResponseEntity.ok(FertilizationResponse.from(fertilizationService.recommend(id, layerId,
                new RecommendFertilizationService.Input(body.expectedYield(), body.croppingOrder(), body.previousCrop(),
                        history),
                jwt.getSubject())));
    }
}
