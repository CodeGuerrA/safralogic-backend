package com.safralogic.backend.modules.ai.infrastructure.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.ai.infrastructure.tools.FarmTools;
import com.safralogic.backend.modules.ai.infrastructure.tools.ProducerTools;
import com.safralogic.backend.modules.ai.infrastructure.tools.RespondeAgroApiTools;

@Configuration
@EnableConfigurationProperties(AgroApiProperties.class)
public class AiConfig {

    @Bean
    public ChatMemory chatMemory() {
        return MessageWindowChatMemory.builder()
                .maxMessages(20)
                .build();
    }

    @Bean
    public ChatClient chatAgent(ChatClient.Builder builder, RespondeAgroApiTools agroApiTools) {
        return builder
                .defaultTools(agroApiTools)
                .build();
    }

    @Bean
    public ChatClient routerAgent(ChatClient.Builder builder) {
        return builder
                .defaultSystem("""
                            You are a request classifier. Classify the user message into exactly one category.
                            Reply with ONLY the category name, nothing else.

                            Categories:
                            - PRODUCER_REGISTRATION: user wants to register, create, add or manage a producer/farmer
                            - FARM_CREATION: user wants to register, create, add or manage a farm/property/fazenda
                            - GENERAL: anything else (agronomic questions, soil analysis, general conversation, etc.)
                        """)
                .build();
    }

    @Bean
    public ChatClient farmRouterContextAgent(ChatClient.Builder builder) {
        return builder
                .defaultSystem("""
                            You are a message classifier. The user is currently in a farm registration flow.
                            Classify the user message into exactly one category.
                            Reply with ONLY the category name, nothing else.

                            Categories:
                            - FARM_DATA: message contains data being provided for the farm registration
                              (farm name, city, state/UF, producer name,
                              confirmations like "yes", "correct", "ok", "sim", "confirmo")
                            - FARM_CREATION: user explicitly asks to register or add a new farm/property
                            - GENERAL: clearly off-topic (agronomic question, soil analysis, weather,
                              prices, unrelated conversation)
                        """)
                .build();
    }

    @Bean
    public ChatClient routerContextAgent(ChatClient.Builder builder) {
        return builder
                .defaultSystem("""
                            You are a message classifier. The user is currently in a producer registration flow.
                            Classify the user message into exactly one category.
                            Reply with ONLY the category name, nothing else.

                            Categories:
                            - REGISTRATION_DATA: message contains data being provided for the registration
                              (name, email address, phone number, CPF, CNPJ, document numbers,
                              confirmations like "yes", "correct", "ok", "sim", "confirmo")
                            - PRODUCER_REGISTRATION: user explicitly asks to register or add a new producer/farmer
                            - GENERAL: clearly off-topic (agronomic question, soil analysis, weather,
                              prices, unrelated conversation)
                        """)
                .build();
    }

    @Bean
    public ChatClient ocrAgent(ChatClient.Builder builder) {
        return builder.build();
    }

    @Bean
    public ChatClient normalizationAgent(ChatClient.Builder builder) {
        return builder.build();
    }

    @Bean
    public ChatClient toolsAgent(
            ChatClient.Builder builder,
            ProducerTools producerTools,
            FarmTools farmTools,
            RespondeAgroApiTools agroApiTools) {
        return builder
                .defaultSystem(
                        """
                                    Você é um assistente da Safralogic especializado em gestão agropecuária.

                                    Você pode:
                                    - Criar produtores usando as ferramentas apropriadas.
                                    - Criar fazendas para produtores existentes (você pode buscar o produtor pelo nome diretamente na ferramenta de criação de fazenda).
                                    - Responder dúvidas agronômicas usando ferramentas de busca técnica.

                                    Sempre que o usuário quiser cadastrar um produtor ou uma fazenda, utilize a ferramenta correta.
                                """)
                .defaultTools(producerTools, agroApiTools, farmTools)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory()).build())
                .build();
    }

}
