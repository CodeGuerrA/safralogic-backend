package com.safralogic.backend.modules.ai.api.config;

import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.StreamReadConstraints;
import com.safralogic.backend.modules.ai.api.dto.request.ChatRequest;

/**
 * O Jackson recusa string acima de 20.000.000 caracteres por padrão ({@code StreamReadConstraints.maxStringLength}).
 * O anexo do chat vai em base64 e o {@link ChatRequest} aceita até {@link ChatRequest#MAX_BASE64_CHARS}
 * (20.971.520): sem este ajuste, anexo entre os dois valores falharia na leitura do JSON com erro genérico,
 * antes da validação do próprio DTO. O limite sobe só até o teto do anexo, sem abri-lo além disso.
 */
@Configuration
public class ChatJacksonConfig {

    @Bean
    Jackson2ObjectMapperBuilderCustomizer attachmentStringLengthCustomizer() {
        return builder -> builder.postConfigurer(mapper -> {
            JsonFactory factory = mapper.getFactory();
            StreamReadConstraints current = factory.streamReadConstraints();
            factory.setStreamReadConstraints(current.rebuild()
                    .maxStringLength(Math.max(current.getMaxStringLength(), ChatRequest.MAX_BASE64_CHARS))
                    .build());
        });
    }
}
