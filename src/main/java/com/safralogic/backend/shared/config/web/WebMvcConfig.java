package com.safralogic.backend.shared.config.web;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.web.servlet.config.annotation.AsyncSupportConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Override
    public void configureAsyncSupport(AsyncSupportConfigurer configurer) {
        configurer.setTaskExecutor(mvcTaskExecutor());
        // Aumenta o timeout padrao de chamadas assincronas para 5 minutos
        configurer.setDefaultTimeout(300_000L);
    }

    @Bean
    public AsyncTaskExecutor mvcTaskExecutor() {
        // Usa Virtual Threads (Loom - Java 21)
        // É a abordagem mais moderna e escalável para I/O e Streaming (SSE)
        SimpleAsyncTaskExecutor executor = new SimpleAsyncTaskExecutor("mvc-async-");
        executor.setVirtualThreads(true);
        return executor;
    }
}
