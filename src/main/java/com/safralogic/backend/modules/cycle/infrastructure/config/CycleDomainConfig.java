package com.safralogic.backend.modules.cycle.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.cycle.domain.service.GenerateCycleName;
import com.safralogic.backend.modules.cycle.domain.service.SeasonEconomics;

/**
 * Registra os serviços de domínio do módulo. O domínio é Java puro, sem anotação do Spring; quem monta
 * os beans é a infraestrutura do próprio módulo.
 */
@Configuration
public class CycleDomainConfig {

    @Bean
    public GenerateCycleName generateCycleName() {
        return new GenerateCycleName();
    }

    @Bean
    public SeasonEconomics seasonEconomics() {
        return new SeasonEconomics();
    }
}
