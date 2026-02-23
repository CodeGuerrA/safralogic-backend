package com.safralogic.backend.modules.user.infrastructure.external.email.config;

import java.util.concurrent.Executor;

import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Configuracao do pool de threads para envio assincrono de emails.
 *
 * <p>Cria o bean {@code emailTaskExecutor} (ThreadPoolTaskExecutor) usado
 * pelo {@code @Async("emailTaskExecutor")} no {@link EmailNotificationAdapter}.
 * As propriedades do pool (corePoolSize, maxPoolSize, queueCapacity) sao
 * lidas do {@link EmailAsyncProperties} via {@code application.yml}.</p>
 *
 * <p>Implementa {@link AsyncConfigurer} para registrar o
 * {@link EmailAsyncExceptionHandler}, que captura excecoes em threads assincronas
 * que de outra forma seriam silenciosamente perdidas.</p>
 *
 * @see EmailAsyncProperties
 * @see EmailAsyncExceptionHandler
 */
@Slf4j
@Configuration
@EnableAsync
@RequiredArgsConstructor
public class EmailAsyncConfig implements AsyncConfigurer {

    private static final int AWAIT_TERMINATION_SECONDS = 60;

    private final EmailAsyncProperties properties;
    private final EmailAsyncExceptionHandler exceptionHandler;

    /**
     * Cria e configura o pool de threads para envio assincrono de emails.
     * Aguarda ate 60 segundos para tarefas em andamento no shutdown da aplicacao.
     *
     * @return executor configurado com as propriedades do {@link EmailAsyncProperties}
     */
    @Bean(name = "emailTaskExecutor")
    public ThreadPoolTaskExecutor emailTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(properties.corePoolSize());
        executor.setMaxPoolSize(properties.maxPoolSize());
        executor.setQueueCapacity(properties.queueCapacity());
        executor.setThreadNamePrefix(properties.threadNamePrefix());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(AWAIT_TERMINATION_SECONDS);
        executor.initialize();

        log.info("Email ThreadPool configurado: corePoolSize={}, maxPoolSize={}, queueCapacity={}",
                properties.corePoolSize(),
                properties.maxPoolSize(),
                properties.queueCapacity());

        return executor;
    }

    /** {@inheritDoc} */
    @Override
    public Executor getAsyncExecutor() {
        return emailTaskExecutor();
    }

    /** {@inheritDoc} */
    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return exceptionHandler;
    }
}
