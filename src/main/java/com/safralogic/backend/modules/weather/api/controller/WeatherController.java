package com.safralogic.backend.modules.weather.api.controller;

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

import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.weather.api.dto.response.FarmForecastResponse;
import com.safralogic.backend.modules.weather.api.dto.response.OperationWeatherResponse;
import com.safralogic.backend.modules.weather.application.service.AssessOperationWeatherService;
import com.safralogic.backend.modules.weather.application.service.GetFarmForecastService;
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
    private final GetFarmForecastService getFarmForecastService;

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

    @GetMapping("/farms/{farmId}/forecast")
    @Operation(summary = "Previsão de 16 dias da fazenda", description = """
            Previsão diária da localização da fazenda, para o app guardar no aparelho e calcular o
            risco das operações sem sinal. Só responde fazenda da conta do usuário. availability
            UNAVAILABLE (com reason) quando a fazenda não foi localizada ou o provedor falhou.
            """)
    public ResponseEntity<FarmForecastResponse> getFarmForecast(
            @PathVariable Long farmId,
            @AuthenticationPrincipal Jwt jwt) {

        log.info("context=getFarmForecast, farmId={}", farmId);

        return ResponseEntity.ok(FarmForecastResponse.from(
                farmId, getFarmForecastService.execute(farmId, jwt.getSubject())));
    }
}
