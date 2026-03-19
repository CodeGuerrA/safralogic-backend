package com.safralogic.backend.shared.config.bean;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.cycle.domain.service.GenerateCycleName;
import com.safralogic.backend.modules.user.domain.service.NameNormalizer;
import com.safralogic.backend.modules.user.domain.service.UsernameGenerator;

@Configuration
public class DomainServiceConfig {

    @Bean
    public UsernameGenerator usernameGenerator() {
        return new UsernameGenerator();
    }

    @Bean
    public NameNormalizer nameNormalizer() {
        return new NameNormalizer();
    }

    @Bean
    public GenerateCycleName generateCycleName() {
        return new GenerateCycleName();
    }
}
