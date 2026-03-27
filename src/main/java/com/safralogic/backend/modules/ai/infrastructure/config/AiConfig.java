package com.safralogic.backend.modules.ai.infrastructure.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.ai.infrastructure.tools.ProducerTools;

@Configuration
public class AiConfig {

    @Bean
    public ChatClient chatAgent(ChatClient.Builder builder, ProducerTools producerTools) {
        return builder
                .defaultSystem("Você é um assistente da Safralogic que explica dados agrícolas.")
                .defaultTools(producerTools)
                .build();
    }

    @Bean
    public ChatClient ocrAgent(ChatClient.Builder builder) {
        return builder
                .defaultSystem(
                        "Você é um Especialista em Vision da Safralogic. Sua missão é a extração técnica de alta fidelidade.")
                .build();
    }

}
