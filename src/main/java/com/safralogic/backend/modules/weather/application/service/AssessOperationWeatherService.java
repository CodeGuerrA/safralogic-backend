package com.safralogic.backend.modules.weather.application.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.weather.domain.model.Coordinates;
import com.safralogic.backend.modules.weather.domain.model.DailyForecast;
import com.safralogic.backend.modules.weather.domain.model.OperationWeatherAssessment;
import com.safralogic.backend.modules.weather.domain.port.WeatherForecastPort;
import com.safralogic.backend.modules.weather.domain.service.OperationWeatherRiskAnalyzer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Avalia o risco climático de uma operação antes de ela ser agendada.
 *
 * Encadeia talhão → fazenda → coordenada → previsão → regra agronômica. Cada
 * etapa que não se completa vira um estado explícito (NO_FORECAST ou
 * UNAVAILABLE), nunca uma resposta vazia que pareça "está tudo certo".
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AssessOperationWeatherService {

    private final FieldModuleFacade fieldModuleFacade;
    private final FarmModuleFacade farmModuleFacade;
    private final FarmCoordinatesResolver coordinatesResolver;
    private final WeatherForecastPort weatherForecastPort;
    private final OperationWeatherRiskAnalyzer riskAnalyzer;

    public OperationWeatherAssessment execute(Long fieldId, OperationType type, LocalDate date, String userId) {
        // Não há checagem de "data no passado" pelo relógio do servidor: ele roda em
        // UTC e o Brasil é UTC-3, então às 21h daqui o servidor já virou o dia e
        // recusaria uma operação agendada para hoje. Quem decide é o provedor — a
        // janela que ele devolve já está no fuso da própria coordenada, e data fora
        // dela simplesmente não é encontrada.
        Field field = fieldModuleFacade.findFieldById(fieldId, userId);
        Farm farm = farmModuleFacade.findFarmById(field.getFarmId(), userId);

        Optional<Coordinates> coordinates = coordinatesResolver.resolve(farm);
        if (coordinates.isEmpty()) {
            log.warn("context=assessWeather, action=geocode, result=notFound, farmId={}, city={}, state={}",
                    farm.getId(), farm.getCity(), farm.getState());
            return OperationWeatherAssessment.unavailable(
                    coordinatesResolver.notFoundMessage(farm));
        }

        Optional<DailyForecast> forecast = weatherForecastPort.findDailyForecast(coordinates.get(), date);
        if (forecast.isEmpty()) {
            return OperationWeatherAssessment.noForecast(
                    "Sem previsão disponível para %s.".formatted(date));
        }

        if (!riskAnalyzer.hasRule(type)) {
            return OperationWeatherAssessment.assessedWithoutRule(forecast.get());
        }

        List<String> missing = riskAnalyzer.missingVariables(type, forecast.get());
        if (!missing.isEmpty()) {
            // Dado ausente não vira zero nem "sem risco": sem o dado que a regra usa, não há avaliação.
            return OperationWeatherAssessment.noForecast(
                    "A previsão de %s não trouxe %s. Não dá para avaliar o risco.".formatted(
                            date, String.join(" e ", missing)));
        }

        return OperationWeatherAssessment.assessed(riskAnalyzer.analyze(type, forecast.get()), forecast.get());
    }


}
