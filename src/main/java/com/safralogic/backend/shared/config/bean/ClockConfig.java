package com.safralogic.backend.shared.config.bean;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.shared.util.BrazilDateTime;

/**
 * O relógio injetável do sistema, no mesmo fuso que grava created_at/updated_at (BrazilDateTime). A janela
 * de 5 minutos do sync e o corte da recuperação de relatórios comparam as duas pontas no mesmo relógio: fuso
 * diferente esconderia linhas por horas. Mora no núcleo comum porque mais de um módulo o usa.
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock brazilClock() {
        return Clock.system(BrazilDateTime.ZONE);
    }
}
