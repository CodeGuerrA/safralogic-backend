package com.safralogic.backend.modules.reports.api.controller;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.safralogic.backend.modules.reports.application.service.ExportSoilCalculationService;
import com.safralogic.backend.modules.reports.application.service.ExportSoilCalculationService.ExportedFile;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
@Tag(name = "Reports", description = "Relatórios e exportações")
public class SoilCalculationExportController {

    private static final MediaType TEXT_CSV_UTF8 = MediaType.parseMediaType("text/csv;charset=UTF-8");

    private final ExportSoilCalculationService exportService;

    @GetMapping("/soil-calculations/{id}/pdf")
    @Operation(summary = "PDF da recomendação de um cálculo gravado", description = """
            Gera, a partir do snapshot gravado (nunca recalculado), o documento que o agrônomo assina:
            identificação do talhão, origem dos teores, resultado, entradas, fita completa com a fonte de
            cada passo, premissas do método e o bloco do responsável técnico com as linhas de título
            profissional, CREA e ART (Lei 5.194/1966, art. 14), preenchidas à mão.
            """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "PDF como anexo"),
            @ApiResponse(responseCode = "404", description = "Cálculo não encontrado para este usuário")
    })
    public ResponseEntity<byte[]> pdf(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return attachment(exportService.pdf(id, jwt.getSubject(), JwtDisplayName.of(jwt)), MediaType.APPLICATION_PDF);
    }

    @GetMapping("/fields/{fieldId}/soil-calculations/csv")
    @Operation(summary = "CSV do histórico de cálculos do talhão", description = """
            Uma linha por valor (data; cálculo; método; tipo; campo; valor; unidade) de todos os cálculos
            gravados do talhão, do mais novo ao mais antigo. Separador ";", vírgula decimal e UTF-8 com
            BOM para o Excel em pt-BR; texto que começa com =, +, - ou @ é neutralizado (CSV Injection).
            """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "CSV como anexo"),
            @ApiResponse(responseCode = "404", description = "Talhão não encontrado para este usuário")
    })
    public ResponseEntity<byte[]> csv(@PathVariable Long fieldId, @AuthenticationPrincipal Jwt jwt) {
        return attachment(exportService.csv(fieldId, jwt.getSubject()), TEXT_CSV_UTF8);
    }

    private static ResponseEntity<byte[]> attachment(ExportedFile file, MediaType type) {
        return ResponseEntity.ok()
                .contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.fileName()).build().toString())
                .body(file.content());
    }
}
