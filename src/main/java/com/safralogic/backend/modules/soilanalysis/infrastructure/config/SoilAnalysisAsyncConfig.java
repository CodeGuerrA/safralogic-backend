package com.safralogic.backend.modules.soilanalysis.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Pool dedicado à leitura do laudo.
 *
 * Sem isto, o @Async sem qualificador cai no executor padrão da aplicação, que
 * é o do módulo de e-mail (EmailAsyncConfig implementa AsyncConfigurer). Uma
 * extração leva ~15s e vários laudos enviados juntos ocupariam as threads de
 * e-mail, atrasando coisas como recuperação de senha.
 *
 * Pool pequeno de propósito: cada extração é uma chamada paga ao modelo, então
 * enfileirar é melhor que disparar tudo de uma vez.
 */
@Configuration
public class SoilAnalysisAsyncConfig {

    @Bean(name = "soilAnalysisTaskExecutor")
    public ThreadPoolTaskExecutor soilAnalysisTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("SoilExtract-");
        executor.initialize();
        return executor;
    }
}
