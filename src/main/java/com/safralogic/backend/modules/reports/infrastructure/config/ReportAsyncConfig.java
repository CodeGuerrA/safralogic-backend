package com.safralogic.backend.modules.reports.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.retry.support.RetryTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Pool e política de nova tentativa da geração de relatórios (RNF07).
 *
 * <p>Pool próprio pelo mesmo motivo do SoilAnalysisAsyncConfig: sem qualificador, o @Async cairia no pool do
 * e-mail (EmailAsyncConfig é o AsyncConfigurer), e relatórios com IA prenderiam as threads da recuperação de
 * senha. Pool pequeno e fila limitada: relatório com IA é chamada paga, e acima da fila o pedido falha na
 * hora (SYSTEM_BUSY) em vez de esperar sem fim.
 */
@Configuration
@EnableScheduling
public class ReportAsyncConfig {

    @Bean(name = "reportTaskExecutor")
    public ThreadPoolTaskExecutor reportTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        // Núcleo igual ao máximo: com fila limitada, o ThreadPoolExecutor só passa do núcleo quando a fila enche,
        // então "2 a 4" rodaria 50 pedidos em 2 threads. As 4 sobem com a carga e as paradas se desligam
        // (Carlos, 09/11/2026: "Usar as 4 threads").
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(4);
        executor.setAllowCoreThreadTimeOut(true);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("ReportGen-");
        executor.initialize();
        return executor;
    }

    /** Só o arquivamento é retentado (ReportGenerationJob): 3 tentativas, esperas de 1 s e 2 s. */
    @Bean(name = "reportArchiveRetry")
    public RetryTemplate reportArchiveRetry() {
        return RetryTemplate.builder()
                .maxAttempts(3)
                .exponentialBackoff(1000, 2, 4000)
                .retryOn(RuntimeException.class)
                .build();
    }
}
