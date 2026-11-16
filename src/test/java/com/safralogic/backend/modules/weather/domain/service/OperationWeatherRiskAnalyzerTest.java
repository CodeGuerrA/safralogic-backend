package com.safralogic.backend.modules.weather.domain.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.weather.domain.model.DailyForecast;
import com.safralogic.backend.modules.weather.domain.model.RiskLevel;
import com.safralogic.backend.modules.weather.domain.model.WeatherRisk;

/**
 * Casos de referência da regra de risco. A porta em Dart do app
 * (test/operation_weather_risk_analyzer_test.dart) repete exatamente estes casos:
 * mudou aqui, muda lá.
 */
class OperationWeatherRiskAnalyzerTest {

    private final OperationWeatherRiskAnalyzer analyzer = new OperationWeatherRiskAnalyzer();

    private static DailyForecast day(double wind, double rain, double humidity) {
        return new DailyForecast(LocalDate.of(2026, 11, 20), wind, rain, 0, humidity, 30.0, 18.0);
    }

    @Test
    @DisplayName("Pulverização com vento acima de 10 km/h, chuva e umidade baixa: três riscos")
    void spraying_everythingWrong() {
        List<WeatherRisk> risks = analyzer.analyze(OperationType.SPRAYING, day(18.2, 2.5, 43));

        assertEquals(List.of(
                WeatherRisk.high("Vento de 18 km/h inadequado (deriva)."),
                WeatherRisk.high("Chuva prevista de 2,5 mm (lavagem do produto)."),
                WeatherRisk.medium("Umidade baixa (43%). Risco de evaporação.")), risks);
    }

    @Test
    @DisplayName("Pulverização no limite (vento 10, umidade 50, chuva 0.09): sem risco")
    void spraying_atTheLimit_noRisk() {
        assertTrue(analyzer.analyze(OperationType.SPRAYING, day(10.0, 0.09, 50.0)).isEmpty());
    }

    @Test
    @DisplayName("Chuva de 0,1 mm já conta na pulverização")
    void spraying_rainAtThreshold() {
        List<WeatherRisk> risks = analyzer.analyze(OperationType.SPRAYING, day(5, 0.1, 70));

        assertEquals(List.of(WeatherRisk.high("Chuva prevista de 0,1 mm (lavagem do produto).")), risks);
    }

    @Test
    @DisplayName("Colheita com chuva: risco alto")
    void harvesting_rain() {
        List<WeatherRisk> risks = analyzer.analyze(OperationType.HARVESTING, day(30, 0.1, 20));

        assertEquals(List.of(
                WeatherRisk.high("Chuva prevista de 0,1 mm impede a colheita (umidade do grão).")), risks);
    }

    @Test
    @DisplayName("Colheita sem chuva ignora vento e umidade")
    void harvesting_dry_noRisk() {
        assertTrue(analyzer.analyze(OperationType.HARVESTING, day(30, 0.0, 20)).isEmpty());
    }

    @Test
    @DisplayName("Plantio: 9.9 mm não alerta, 10 mm alerta como médio")
    void planting_heavyRain() {
        assertTrue(analyzer.analyze(OperationType.PLANTING, day(0, 9.9, 80)).isEmpty());

        List<WeatherRisk> risks = analyzer.analyze(OperationType.PLANTING, day(0, 10.0, 80));
        assertEquals(1, risks.size());
        assertEquals(RiskLevel.MEDIUM, risks.get(0).level());
        assertEquals("Chuva forte de 10,0 mm. Solo pode estar encharcado.", risks.get(0).message());
    }

    @Test
    @DisplayName("Adubação, calagem e outro não têm regra")
    void noRuleTypes() {
        DailyForecast bad = day(40, 50, 10);
        assertTrue(analyzer.analyze(OperationType.FERTILIZING, bad).isEmpty());
        assertTrue(analyzer.analyze(OperationType.LIMING, bad).isEmpty());
        assertTrue(analyzer.analyze(OperationType.OTHER, bad).isEmpty());
    }

    private static DailyForecast dayWithout(Double wind, Double rain, Double humidity) {
        return new DailyForecast(LocalDate.of(2026, 11, 20), wind, rain, 0, humidity, 30.0, 18.0);
    }

    @Test
    @DisplayName("Pulverização sem dado de vento ou de umidade: diz o que falta, não conclui 0")
    void spraying_namesTheVariablesThatAreMissing() {
        assertEquals(List.of("vento", "umidade"),
                analyzer.missingVariables(OperationType.SPRAYING, dayWithout(null, 0.0, null)));
        assertTrue(analyzer.missingVariables(OperationType.SPRAYING, dayWithout(5.0, 0.0, 60.0)).isEmpty());
    }

    @Test
    @DisplayName("Só conta o dado que a regra do tipo usa: colheita não precisa de vento")
    void harvesting_onlyNeedsRain() {
        assertTrue(analyzer.missingVariables(OperationType.HARVESTING, dayWithout(null, 0.0, null)).isEmpty());
        assertEquals(List.of("chuva"),
                analyzer.missingVariables(OperationType.HARVESTING, dayWithout(5.0, null, 60.0)));
        assertTrue(analyzer.missingVariables(OperationType.FERTILIZING, dayWithout(null, null, null)).isEmpty());
    }

    @ParameterizedTest
    @EnumSource(value = OperationType.class, names = {"FERTILIZING", "LIMING", "OTHER"})
    @DisplayName("Adubação, calagem e outro não têm regra: hasRule é falso, para não serem lidos como 'sem risco'")
    void typesWithoutRule_reportNoRule(OperationType type) {
        assertFalse(analyzer.hasRule(type));
        assertTrue(analyzer.analyze(type, day(50, 30, 10)).isEmpty());
    }

    @ParameterizedTest
    @EnumSource(value = OperationType.class, names = {"SPRAYING", "HARVESTING", "PLANTING"})
    @DisplayName("Pulverização, colheita e plantio têm regra")
    void typesWithRule_reportRule(OperationType type) {
        assertTrue(analyzer.hasRule(type));
    }
}
