package com.safralogic.backend.modules.weather.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.weather.domain.service.OperationWeatherRiskAnalyzer;

/**
 * Registra os serviços de domínio do clima. O domínio é Java puro, sem anotação do Spring; quem monta o
 * bean é a infraestrutura do próprio módulo.
 */
@Configuration
public class WeatherDomainConfig {

    @Bean
    public OperationWeatherRiskAnalyzer operationWeatherRiskAnalyzer() {
        return new OperationWeatherRiskAnalyzer();
    }
}
