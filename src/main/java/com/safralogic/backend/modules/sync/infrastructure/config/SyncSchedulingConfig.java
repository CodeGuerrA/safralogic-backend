package com.safralogic.backend.modules.sync.infrastructure.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Liga o agendamento para a purga de lápides. O {@code @EnableScheduling} de reports já vale para a
 * aplicação inteira, mas o sync não deve depender, em silêncio, da configuração de outro módulo; ligar duas
 * vezes é inofensivo.
 */
@Configuration
@EnableScheduling
public class SyncSchedulingConfig {
}
