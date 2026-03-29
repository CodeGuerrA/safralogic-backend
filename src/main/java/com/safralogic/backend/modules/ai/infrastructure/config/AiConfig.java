package com.safralogic.backend.modules.ai.infrastructure.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.ai.infrastructure.tools.*;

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
    public ChatClient chatAgent(ChatClient.Builder builder, RespondeAgroApiTools agroApiTools,
            AgrofitTools agrofitTools) {
        return builder
                .defaultTools(agroApiTools, agrofitTools)
                .build();
    }

    @Bean
    public ChatClient routerAgent(ChatClient.Builder builder) {
        return builder
                .defaultSystem(
                        """
                                    You are a request classifier. Classify the user message into exactly one category.
                                    Reply with ONLY the category name, nothing else.

                                    Categories:
                                    - PRODUCER_REGISTRATION: user wants to register, create, add, list, view or manage a producer/farmer
                                    - FARM_CREATION: user wants to register, create, add or manage a farm/property/fazenda
                                    - OPERATION_QUERY: user asks about scheduled, pending, or registered operations (operações marcadas, agendadas, cadastradas, o que está marcado, quais operações temos)
                                    - SOIL_ANALYSIS_QUERY: user asks about soil analyses stored in the system for a specific field/talhão, or wants to extract/read data from a stored soil analysis PDF (análises de solo do talhão X, extraia os dados da análise, quais análises tem no talhão Y)
                                    - GENERAL: anything else (agronomic calculations, general conversation, weather, prices, etc.)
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
            OperationTools operationTools,
            SoilAnalysisTools soilAnalysisTools,
            RespondeAgroApiTools agroApiTools,
            AgrofitTools agrofitTools) {
        return builder
                .defaultSystem(
                        """
                                    Você é um assistente da Safralogic especializado em gestão agropecuária.

                                    Você pode:
                                    - Cadastrar novos produtores.
                                    - Listar todos os produtores cadastrados do usuário autenticado.
                                    - Criar fazendas para produtores existentes (você pode buscar o produtor pelo nome diretamente na ferramenta de criação de fazenda).
                                    - Consultar as operações do mês atual agrupadas por fazenda e talhão (use listOperationsThisMonth).
                                    - Listar análises de solo de um talhão específico (use listSoilAnalysesByField).
                                    - Extrair e exibir dados de uma análise de solo armazenada (use extractSoilAnalysisData).
                                    - Responder dúvidas agronômicas usando ferramentas de busca técnica.
                                    - Consultar defensivos agrícolas registrados no MAPA via AGROFIT.

                                    Sempre que o usuário perguntar sobre operações marcadas ou agendadas, utilize a ferramenta listOperationsThisMonth.
                                    O userId deve ser sempre extraído do contexto da requisição.
                                """)
                .defaultTools(producerTools, agroApiTools, farmTools, operationTools, soilAnalysisTools, agrofitTools)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory()).build())
                .build();
    }

}
