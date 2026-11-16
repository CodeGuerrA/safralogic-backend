package com.safralogic.backend.modules.ndvi.api.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.safralogic.backend.modules.ndvi.api.dto.response.VegetationSeriesResponse;
import com.safralogic.backend.modules.ndvi.application.service.GetFieldVegetationService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/api/v1/ndvi")
@RequiredArgsConstructor
@Tag(name = "NDVI", description = "Índice de vegetação por satélite do talhão")
public class NdviController {

    private final GetFieldVegetationService getFieldVegetationService;

    @GetMapping("/fields/{fieldId}/series")
    @Operation(summary = "Série de vigor do talhão", description = """
            NDVI e EVI de cada imagem do Sentinel-2 (10 m) no ponto do talhão, na safra atual e na anterior
            para comparar. Sem from e to, usa a safra mais recente do talhão. Só responde talhão da conta do
            usuário (404 nos demais). availability diferente de AVAILABLE nunca quer dizer lavoura saudável.
            partial=true: parte das imagens ainda está sendo lida, pergunte de novo em alguns segundos.
            """)
    public ResponseEntity<VegetationSeriesResponse> getSeries(
            @PathVariable Long fieldId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @AuthenticationPrincipal Jwt jwt) {

        log.info("context=getVegetationSeries, fieldId={}", fieldId);
        return ResponseEntity.ok(VegetationSeriesResponse.from(
                getFieldVegetationService.execute(fieldId, jwt.getSubject(), from, to)));
    }
}
