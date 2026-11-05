package com.safralogic.backend.modules.sync.infrastructure.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.shared.util.BrazilDateTime;

@Configuration
class SyncConfig {

    /**
     * Mesmo fuso que grava created_at/updated_at (BrazilDateTime): a janela de 5 minutos compara as duas
     * pontas no mesmo relógio. Fuso diferente esconderia linhas por horas.
     */
    @Bean
    Clock syncClock() {
        return Clock.system(BrazilDateTime.ZONE);
    }
}
