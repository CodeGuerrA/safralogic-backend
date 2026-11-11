package com.safralogic.backend.modules.weather.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.weather.domain.service.OperationWeatherRiskAnalyzer;

/** O domínio não conhece o Spring: o bean do analisador de risco é montado pela configuração do módulo. */
class WeatherDomainConfigTest {

    @Test
    void riskAnalyzer_isRegisteredByTheModuleConfig() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(
                WeatherDomainConfig.class)) {
            assertThat(context.getBean(OperationWeatherRiskAnalyzer.class)).isNotNull();
        }
    }

    @Test
    void riskAnalyzer_carriesNoSpringStereotype() {
        assertThat(OperationWeatherRiskAnalyzer.class.isAnnotationPresent(Component.class)).isFalse();
        assertThat(OperationWeatherRiskAnalyzer.class.getAnnotations())
                .noneMatch(annotation -> annotation.annotationType().isAnnotationPresent(Component.class));
    }
}
