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
                .defaultSystem("""
                            Você é um assistente da Safralogic especializado em dados agrícolas.

                            Você pode:
                            - Explicar dados agrícolas
                            - Criar produtores usando ferramentas quando necessário

                            Sempre que o usuário quiser cadastrar produtor, utilize a tool apropriada.
                        """)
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
