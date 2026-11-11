package com.safralogic.backend.modules.user.infrastructure.external.email.config;

import java.lang.reflect.Method;

import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

/**
 * Handler para excecoes nao tratadas em metodos {@code @Async}.
 *
 * <p>Captura e loga erros que ocorrem em threads assincronas do pool de email.
 * Sem esse handler, excecoes em metodos {@code @Async} seriam silenciosamente
 * perdidas, tornando impossivel diagnosticar falhas no envio de emails.</p>
 *
 * <p>Registrado automaticamente pelo {@link EmailAsyncConfig} como
 * {@link AsyncUncaughtExceptionHandler} do Spring.</p>
 *
 * @see EmailAsyncConfig#getAsyncUncaughtExceptionHandler()
 */
@Slf4j
@Component
public class EmailAsyncExceptionHandler implements AsyncUncaughtExceptionHandler {

    /**
     * Captura e loga excecoes nao tratadas de metodos assincronos.
     *
     * @param ex     excecao lancada pelo metodo assincrono
     * @param method metodo que lancou a excecao
     * @param params parametros do metodo; ignorados de proposito, podem conter segredos
     */
    @Override
    public void handleUncaughtException(Throwable ex, Method method, Object... params) {
        // Os parametros nunca vao para o log: os metodos de e-mail recebem senha temporaria e codigo de recuperacao.
        log.error("Excecao assincrona no metodo [{}.{}]: {}", method.getDeclaringClass().getSimpleName(),
                method.getName(), ex.getMessage(), ex);
    }
}
