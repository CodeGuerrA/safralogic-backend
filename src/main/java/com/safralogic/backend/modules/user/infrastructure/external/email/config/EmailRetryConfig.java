package com.safralogic.backend.modules.user.infrastructure.external.email.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.retry.annotation.EnableRetry;

/**
 * Habilita o mecanismo de Spring Retry para o modulo de email.
 *
 * <p>Com {@code @EnableRetry}, metodos anotados com {@code @Retryable}
 * (como {@code EmailSenderService.send()}) tentam novamente automaticamente
 * em caso de falha, com backoff exponencial configuravel.</p>
 *
 * <p>Exemplo de fluxo: SMTP falha → aguarda 2s → tenta novamente → aguarda 4s → ultima tentativa.</p>
 *
 * @see EmailSenderService
 */
@Configuration
@EnableRetry
public class EmailRetryConfig {
}
