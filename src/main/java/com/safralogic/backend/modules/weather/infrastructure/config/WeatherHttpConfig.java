package com.safralogic.backend.modules.weather.infrastructure.config;

import java.time.Duration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import lombok.RequiredArgsConstructor;

/**
 * Cliente HTTP dedicado ao clima, com timeout curto e próprio.
 *
 * Por que não reusar o RestClient compartilhado: application.properties define
 * spring.http.client.connect-timeout=60s, adequado para as chamadas de IA e
 * péssimo aqui — o agrônomo clicaria em salvar e esperaria um minuto por uma
 * informação acessória. Se o provedor estiver lento, desistimos rápido e o
 * agendamento segue sem a previsão.
 */
@Configuration
@RequiredArgsConstructor
public class WeatherHttpConfig {

    private final OpenMeteoProperties properties;

    @Bean
    public RestClient weatherRestClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(properties.connectTimeoutSeconds()));
        factory.setReadTimeout(Duration.ofSeconds(properties.readTimeoutSeconds()));

        return RestClient.builder()
                .requestFactory(factory)
                .build();
    }
}
