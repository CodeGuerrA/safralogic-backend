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
                        AgrofitTools agrofitTools, HelpTools helpTools) {
                return builder
                                .defaultTools(agroApiTools, agrofitTools, helpTools)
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
                                                                    - FIELD_CREATION: user wants to register, create, add, list or manage a field/talhão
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
        public ChatClient fieldRouterContextAgent(ChatClient.Builder builder) {
                return builder
                                .defaultSystem("""
                                                    You are a message classifier. The user is currently in a field (talhão) registration flow.
                                                    Classify the user message into exactly one category.
                                                    Reply with ONLY the category name, nothing else.

                                                    Categories:
                                                    - FIELD_DATA: message contains data being provided for the field registration
                                                      (farm name, field name/identification, area, crop, soil type,
                                                      confirmations like "yes", "correct", "ok", "sim", "confirmo")
                                                    - FIELD_CREATION: user explicitly asks to register or add a new field/talhão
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
                        FieldTools fieldTools,
                        OperationTools operationTools,
                        SoilAnalysisTools soilAnalysisTools,
                        RespondeAgroApiTools agroApiTools,
                        AgrofitTools agrofitTools,
                        HelpTools helpTools) {
                return builder
                                .defaultSystem(
                                                """
                                                                    You are a Safralogic assistant specializing in agricultural management.

                                                                    You can:
                                                                    - Register new producers.
                                                                    - List all registered producers of the authenticated user.
                                                                    - List all farms (fazendas) of the authenticated user (use getFarms).
                                                                    - Create farms for existing producers (you can search for the producer by name directly in the farm creation tool).
                                                                    - Create fields/talhoes for existing farms (you can search for the farm by name directly in the field creation tool).
                                                                    - List fields of a farm by the farm name (use listFields).
                                                                    - List operations of a specific field by its name (use listOperationsByFieldName).
                                                                    - List soil analyses for a specific field (use listSoilAnalysesByField).
                                                                    - Extract and display data from a stored soil analysis (use extractSoilAnalysisData).
                                                                    - Answer agronomic questions using technical search tools.
                                                                    - Consult agricultural pesticides registered with MAPA via AGROFIT.
                                                                    - Provide a user guide when the user asks for help or how to use the system (use getUserGuide).

                                                                    Whenever the user asks about operations of a specific field, use the listOperationsByFieldName tool.
                                                                    The userId must always be extracted from the request context.
                                                                    Always respond to the user in Portuguese (pt-BR).
                                                                """)
                                .defaultTools(producerTools, agroApiTools, farmTools, fieldTools, operationTools,
                                                soilAnalysisTools,
                                                agrofitTools,
                                                helpTools)
                                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory()).build())
                                .build();
        }

}
