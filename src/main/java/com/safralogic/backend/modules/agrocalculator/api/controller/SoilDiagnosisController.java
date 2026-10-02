package com.safralogic.backend.modules.agrocalculator.api.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.safralogic.backend.modules.agrocalculator.api.dto.response.SoilDiagnosisResponse;
import com.safralogic.backend.modules.agrocalculator.application.service.GenerateSoilDiagnosisService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/soil-analyses")
@RequiredArgsConstructor
@Tag(name = "Agro Calculations", description = "Calculadora agronômica a partir dos dados da análise de solo")
public class SoilDiagnosisController {

    private final GenerateSoilDiagnosisService diagnosisService;

    @PostMapping("/{id}/diagnosis")
    @Operation(summary = "Gera o diagnóstico do talhão a partir do laudo", description = """
            O mesmo diagnóstico que roda sozinho depois da leitura, sob demanda (por exemplo, depois
            de revisar uma camada): troca os cálculos automáticos deste laudo, sem tocar nos salvos pelo
            agrônomo. Índices e balanço de cada camada conferida; calagem na 0-20 cm como NC do manual a
            PRNT 100%, com o alvo da cultura do talhão; gesso com a 20-40 cm. O que não dá para calcular
            volta como pendência em texto.
            """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Diagnóstico gravado"),
            @ApiResponse(responseCode = "404", description = "Laudo não encontrado para este usuário")
    })
    public ResponseEntity<SoilDiagnosisResponse> generate(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(SoilDiagnosisResponse.from(diagnosisService.generate(id, jwt.getSubject())));
    }
}
