package com.safralogic.backend.modules.alert.infrastructure.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import com.safralogic.backend.modules.alert.application.service.AlertSettings;
import com.safralogic.backend.modules.alert.domain.service.SoilReportExpiryPolicy;

/**
 * Monta o que o domínio (Java puro) e a aplicação precisam a partir da configuração. O agendamento é ligado
 * aqui também, para o módulo não depender em silêncio da configuração de outro (ligar duas vezes é inofensivo).
 */
@Configuration
@EnableScheduling
@EnableConfigurationProperties(AlertProperties.class)
public class AlertConfig {

    @Bean
    public SoilReportExpiryPolicy soilReportExpiryPolicy(AlertProperties properties) {
        return new SoilReportExpiryPolicy(properties.soilReportMaxAgeMonths());
    }

    @Bean
    public AlertSettings alertSettings(AlertProperties properties) {
        return new AlertSettings(properties.weatherHorizonDays(), properties.overdueLookbackDays());
    }
}
