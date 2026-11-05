package com.safralogic.backend.shared.config.web;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.web.config.PageableHandlerMethodArgumentResolverCustomizer;

/**
 * Teto de itens por página. A propriedade spring.data.web.pageable.max-page-size não vale
 * aqui: com @EnableSpringDataWebSupport a autoconfiguração do Spring Boot fica de fora.
 * O valor acompanha a maior lista em uso (operações por safra, 1000 itens).
 */
@Configuration
public class PageableLimitConfig {

    static final int MAX_PAGE_SIZE = 1000;

    @Bean
    public PageableHandlerMethodArgumentResolverCustomizer pageableLimitCustomizer() {
        return resolver -> resolver.setMaxPageSize(MAX_PAGE_SIZE);
    }
}
