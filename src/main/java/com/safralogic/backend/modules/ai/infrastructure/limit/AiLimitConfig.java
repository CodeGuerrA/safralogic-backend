package com.safralogic.backend.modules.ai.infrastructure.limit;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.ai.application.port.AiUserQuotaPort;

import io.github.bucket4j.TimeMeter;

/** Monta a cota do chat com o relógio do sistema (o construtor único recebe o relógio, para o teste andar o tempo). */
@Configuration
public class AiLimitConfig {

    @Bean
    AiUserQuotaPort aiUserQuota(AiLimitProperties properties) {
        return new BucketAiUserQuota(properties, TimeMeter.SYSTEM_MILLISECONDS);
    }
}
