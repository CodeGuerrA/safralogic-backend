package com.safralogic.backend.modules.weather.api.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.weather.api.dto.response.OperationWeatherResponse;
import com.safralogic.backend.modules.weather.application.service.AssessOperationWeatherService;
import com.safralogic.backend.modules.weather.domain.model.OperationWeatherAssessment;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/api/v1/weather")
@RequiredArgsConstructor
@Tag(name = "Weather", description = "Avaliação climática de operações agrícolas")
public class WeatherController {

    private final AssessOperationWeatherService assessOperationWeatherService;

    @GetMapping("/operation-risk")
    @Operation(summary = "Avalia o risco climático de uma operação", description = """
            Consulta a previsão para a data e a localização da fazenda do talhão e aplica as regras
            agronômicas do tipo de operação. Responde availability=NO_FORECAST quando a data está
            fora da janela de previsão e UNAVAILABLE quando a consulta falha — nesses casos a
            ausência de riscos NÃO significa que a operação é segura.
            """)
    public ResponseEntity<OperationWeatherResponse> assessOperationRisk(
            @RequestParam Long fieldId,
            @RequestParam OperationType type,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @AuthenticationPrincipal Jwt jwt) {

        log.info("context=assessOperationRisk, fieldId={}, type={}, date={}", fieldId, type, date);

        OperationWeatherAssessment assessment = assessOperationWeatherService.execute(
                fieldId, type, date, jwt.getSubject());

        return ResponseEntity.ok(OperationWeatherResponse.from(assessment));
    }
}
