package com.safralogic.backend.modules.ndvi.infrastructure.config;

import java.time.Duration;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import lombok.RequiredArgsConstructor;

/**
 * Cliente HTTP e pool das leituras do satélite.
 *
 * <p>Cliente próprio, com timeout curto: o global (60 s) é para a IA. O pool é o limite de chamadas ao
 * provedor: no máximo {@code maxConcurrentReads} em voo, com fila curta; o que não cabe na fila é recusado
 * (RejectedExecutionException, tratada como "não lida") em vez de empilhar para sempre.
 */
@Configuration
@RequiredArgsConstructor
public class NdviHttpConfig {

    private static final int QUEUE_CAPACITY = 300;

    private final NdviProperties properties;

    @Bean
    public RestClient ndviRestClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(properties.connectTimeoutSeconds()));
        factory.setReadTimeout(Duration.ofSeconds(properties.readTimeoutSeconds()));
        return RestClient.builder().requestFactory(factory).build();
    }

    @Bean(name = "ndviReadExecutor", destroyMethod = "shutdown")
    public Executor ndviReadExecutor() {
        int threads = properties.maxConcurrentReads();
        ThreadPoolExecutor executor = new ThreadPoolExecutor(threads, threads, 30, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(QUEUE_CAPACITY), runnable -> {
                    Thread thread = new Thread(runnable, "ndvi-read");
                    thread.setDaemon(true);
                    return thread;
                });
        executor.allowCoreThreadTimeOut(true);
        return executor;
    }
}
