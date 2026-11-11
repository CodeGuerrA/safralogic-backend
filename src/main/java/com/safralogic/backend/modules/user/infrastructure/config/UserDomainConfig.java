package com.safralogic.backend.modules.user.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.user.domain.service.UsernameGenerator;

/**
 * Registra os serviços de domínio do módulo. O domínio é Java puro, sem anotação do Spring; quem monta
 * os beans é a infraestrutura do próprio módulo.
 */
@Configuration
public class UserDomainConfig {

    @Bean
    public UsernameGenerator usernameGenerator() {
        return new UsernameGenerator();
    }
}
