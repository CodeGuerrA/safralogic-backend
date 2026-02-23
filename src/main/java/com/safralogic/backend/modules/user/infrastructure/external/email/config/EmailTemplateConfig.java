package com.safralogic.backend.modules.user.infrastructure.external.email.config;

import java.nio.charset.StandardCharsets;

import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.templateresolver.SpringResourceTemplateResolver;
import org.thymeleaf.templatemode.TemplateMode;

import lombok.RequiredArgsConstructor;

/**
 * Configuracao do Thymeleaf para processamento de templates de email.
 *
 * <p>Cria dois beans:</p>
 * <ul>
 *   <li>{@code emailTemplateResolver} - resolve templates HTML em {@code resources/templates/email/}</li>
 *   <li>{@code emailTemplateEngine} - engine do Thymeleaf que renderiza os templates com variaveis</li>
 * </ul>
 *
 * <p>Os templates sao cacheados em producao para performance.
 * Encoding UTF-8 e configurado para suporte a caracteres especiais (acentos, etc).</p>
 *
 * @see EmailTemplateProcessor
 */
@Configuration
@RequiredArgsConstructor
public class EmailTemplateConfig {

    private static final String EMAIL_TEMPLATE_PREFIX = "classpath:/templates/email/";
    private static final String EMAIL_TEMPLATE_SUFFIX = ".html";

    private final ApplicationContext applicationContext;

    /**
     * Cria o resolver de templates de email.
     * Busca arquivos HTML em {@code classpath:/templates/email/} com cache habilitado.
     *
     * @return resolver configurado para templates de email
     */
    @Bean
    public SpringResourceTemplateResolver emailTemplateResolver() {
        SpringResourceTemplateResolver resolver = new SpringResourceTemplateResolver();
        resolver.setApplicationContext(applicationContext);
        resolver.setPrefix(EMAIL_TEMPLATE_PREFIX);
        resolver.setSuffix(EMAIL_TEMPLATE_SUFFIX);
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding(StandardCharsets.UTF_8.name());
        resolver.setCacheable(true);
        resolver.setOrder(1);
        resolver.setCheckExistence(true);
        return resolver;
    }

    /**
     * Cria a engine Thymeleaf dedicada para emails, usando o resolver de email.
     *
     * @param emailTemplateResolver resolver de templates de email
     * @return engine configurada para processar templates de email
     */
    @Bean
    public SpringTemplateEngine emailTemplateEngine(SpringResourceTemplateResolver emailTemplateResolver) {
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(emailTemplateResolver);
        return engine;
    }
}
