package com.safralogic.backend.modules.ai.api.config;

import org.springframework.boot.jackson.autoconfigure.JsonFactoryBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;

import com.safralogic.backend.modules.ai.api.dto.request.ChatRequest;

import tools.jackson.core.StreamReadConstraints;

/**
 * Limite de tamanho de string na leitura do corpo HTTP, que no Boot 4 é feita pelo Jackson 3.
 * O anexo do chat vai em base64 e o {@link ChatRequest} aceita até {@link ChatRequest#MAX_BASE64_CHARS}
 * (20.971.520). O padrão do Boot 4.1 é 100.000.000 ({@code spring.jackson.factory.constraints.read.max-string-length}):
 * aqui o limite fica no teto do anexo, sem abri-lo além disso. Roda depois do customizador padrão do Boot (ordem 0).
 */
@Configuration
public class ChatJacksonConfig {

    @Bean
    @Order(1)
    JsonFactoryBuilderCustomizer attachmentStringLengthCustomizer() {
        return builder -> builder.streamReadConstraints(StreamReadConstraints.builder()
                .maxStringLength(ChatRequest.MAX_BASE64_CHARS)
                .build());
    }
}
