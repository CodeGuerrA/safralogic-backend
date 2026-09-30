package com.safralogic.backend.modules.agrocalculator.api.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.safralogic.backend.modules.agrocalculator.api.dto.response.SoilInterpretationResponse;
import com.safralogic.backend.modules.agrocalculator.application.service.InterpretSoilLayerService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/soil-analyses")
@RequiredArgsConstructor
@Tag(name = "Agro Calculations", description = "Calculadora agronômica a partir dos dados da análise de solo")
public class SoilInterpretationController {

    private final InterpretSoilLayerService interpretService;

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
}
