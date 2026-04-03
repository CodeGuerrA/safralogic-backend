package com.safralogic.backend.modules.ai.infrastructure.config;

import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

import com.safralogic.backend.modules.ai.infrastructure.tools.*;

@Configuration
@EnableConfigurationProperties(AgroApiProperties.class)
public class AiConfig {

        @Bean
        public RestClient restClient() {
                return RestClient.create();
        }

        @Bean
        public ChatMemory chatMemory() {
                return MessageWindowChatMemory.builder()
                                .maxMessages(20)
                                .build();
        }

        @Bean
        public ChatClient routerAgent(ChatClient.Builder builder) {
                return builder
                                .defaultOptions(AnthropicChatOptions.builder()
                                                .model("claude-haiku-4-5-20251001")
                                                .maxTokens(256)
                                                .temperature(0.0)
                                                .build())
                                .defaultSystem(
                                                """
                                                                    You are a request classifier. Classify the user message into exactly one category.
                                                                    Reply with ONLY the category name, nothing else.

                                                                    Categories:
                                                                    - PRODUCER_REGISTRATION: user wants to register, create, add, list, view or manage a producer/farmer
                                                                    - FARM_CREATION: user wants to register, create, add or manage a farm/property/fazenda
                                                                    - FIELD_CREATION: user wants to register, create, add, list or manage a field/talhão
                                                                    - OPERATION_QUERY: user asks about scheduled, pending, or registered operations (agenda, operações marcadas, agendadas, cadastradas, o que está marcado, quais operações temos, minhas atividades)
                                                                    - OPERATION_CREATION: user wants to schedule, record, add or create a new operation/activity (agende um plantio, quero marcar uma pulverização, registre uma colheita)
                                                                    - SOIL_ANALYSIS_QUERY: user asks about soil analyses stored in the system for a specific field/talhão, or wants to extract/read data from a stored soil analysis PDF
                                                                    - SIMPLE_AGRO_QUERY: user asks about agronomic topics WITHOUT requesting products or chemicals — includes: what is X, define X, how to manage X, diagnosis of symptoms, IPM/MIP protocols, monitoring guidelines, economic damage thresholds, biological control, planting season, crop rotation, soil science concepts (e.g., "o que é ferrugem asiática", "como manejar lagarta na soja", "manchas amarelas na folha de milho", "nível de dano econômico da cigarrinha")
                                                                    - ORCHESTRATOR_QUERY: user asks for a COMPREHENSIVE response involving products AND management, OR explicitly requests defensivos/fungicidas/inseticidas/herbicidas/produtos, OR asks "o que usar", "qual produto", "quais defensivos", OR combines diagnosis + management + products in the same message (e.g., "lagarta na soja quais defensivos usar", "ferrugem na soja o que é, como manejar e que produto usar", "quais fungicidas registrados para ferrugem", "Roundup", "glifosato")

                                                                    RULES:
                                                                    - ORCHESTRATOR_QUERY takes priority: if the message mentions defensivos / fungicida / inseticida / herbicida / produto / "o que usar" / "qual produto" / "tratamento químico" → always choose ORCHESTRATOR_QUERY.
                                                                    - SIMPLE_AGRO_QUERY: purely about understanding, diagnosis, or management — no chemical product intent.
                                                                    - When in doubt between SIMPLE_AGRO_QUERY and ORCHESTRATOR_QUERY, choose ORCHESTRATOR_QUERY.
                                                                    - When in doubt between any single-domain category and ORCHESTRATOR_QUERY, choose ORCHESTRATOR_QUERY.
                                                                """)
                                .build();
        }

        @Bean
        public ChatClient agroTermosAgent(
                        ChatClient.Builder builder,
                        AgroTermosTools agroTermosTools) {
                return builder
                                .defaultOptions(AnthropicChatOptions.builder()
                                                .model("claude-haiku-4-5-20251001")
                                                .maxTokens(4096)
                                                .temperature(0.0)
                                                .build())
                                .defaultTools(agroTermosTools)
                                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory()).build())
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
                                                                    - Provide a user guide when the user asks for help or how to use the system (use getUserGuide).

                                                                    Whenever the user asks about operations of a specific field, use the listOperationsByFieldName tool.
                                                                    The userId must always be extracted from the request context.
                                                                    Always respond to the user in Portuguese (pt-BR).
                                                                """)
                                .defaultTools(producerTools, farmTools, fieldTools, operationTools,
                                                soilAnalysisTools,
                                                helpTools)
                                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory()).build())
                                .build();
        }

        @Bean
        public ChatClient agrofitAgent(
                        ChatClient.Builder builder,
                        AgrofitTools agrofitTools) {
                return builder
                                .defaultOptions(AnthropicChatOptions.builder()
                                                .model("claude-haiku-4-5-20251001")
                                                .maxTokens(4096)
                                                .temperature(0.0)
                                                .build())
                                .defaultTools(agrofitTools)
                                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory()).build())
                                .build();
        }

        @Bean
        public ChatClient respondeAgroAgent(
                        ChatClient.Builder builder,
                        RespondeAgroApiTools respondeAgroApiTools) {
                return builder
                                .defaultOptions(AnthropicChatOptions.builder()
                                                .model("claude-haiku-4-5-20251001")
                                                .maxTokens(8192)
                                                .temperature(0.0)
                                                .build())
                                .defaultTools(respondeAgroApiTools)
                                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory()).build())
                                .build();
        }

        @Bean
        public ChatClient orchestratorAgent(
                        ChatClient.Builder builder,
                        OrchestratorTools orchestratorTools) {
                return builder
                                .defaultOptions(AnthropicChatOptions.builder()
                                                .model("claude-sonnet-4-6")
                                                .temperature(0.0)
                                                .maxTokens(8192)
                                                .build())
                                .defaultTools(orchestratorTools)
                                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory()).build())
                                .build();
        }

}
