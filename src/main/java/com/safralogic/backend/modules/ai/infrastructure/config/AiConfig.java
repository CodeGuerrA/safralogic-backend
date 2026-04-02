package com.safralogic.backend.modules.ai.infrastructure.config;

import org.springframework.ai.anthropic.AnthropicChatOptions;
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
    public ChatClient routerAgent(ChatClient.Builder builder) {
        return builder
                .defaultOptions(AnthropicChatOptions.builder()
                        .model("claude-haiku-4-5-20251001")
                        .maxTokens(256)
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
                                    - SOIL_ANALYSIS_QUERY: user asks about soil analyses stored in the system for a specific field/talhão, or wants to extract/read data from a stored soil analysis PDF (análises de solo do talhão X, extraia os dados da análise, quais análises tem no talhão Y)
                                    - AGROTERMOS_QUERY: user asks ONLY for the definition, scientific name, meaning, or concept map of a single agronomic term — no management or product question involved (e.g., "o que é adubação verde", "defina lixiviação", "qual o significado de MIP", "qual o nome científico da ferrugem asiática", "como se relaciona resistência com pragas")
                                    - AGROFIT_QUERY: user asks ONLY about registered products, commercial brands, active ingredients, or registration numbers — pest and crop are clearly stated, no management or terminology question involved (e.g., "quais fungicidas registrados para ferrugem na soja", "qual defensivo para lagarta do cartucho no milho", "marcas de glifosato", "registro do Roundup")
                                    - RESPONDE_AGRO_QUERY: user asks ONLY about management practices, cultural control, IPM, diagnosis, or agronomic guidance — no product listing or terminology definition requested (e.g., "como manejar ferrugem na soja", "quais pragas afetam o café", "dicas para plantio de milho", "como fazer rotação de culturas", "nível de dano econômico da lagarta")
                                    - ORCHESTRATOR_QUERY: user asks about TWO OR MORE domains in the same message — any combination of: diagnosis/identification + management + products (e.g., "minha soja está com manchas, o que é, como manejar e quais produtos usar", "apareceram lagartas no milho o que faço e que produto usar", "como identificar e tratar ferrugem e quais fungicidas são registrados", "o que pode ser isso, como controlar e tem algum defensivo autorizado")

                                    RULES:
                                    - ORCHESTRATOR_QUERY takes priority: if the message asks for management AND products, or diagnosis AND products, or all three — always choose ORCHESTRATOR_QUERY.
                                    - AGROFIT_QUERY is ONLY for pure product-registry lookups with no management question.
                                    - RESPONDE_AGRO_QUERY is ONLY when the user asks solely about management/diagnosis with no product request.
                                    - When in doubt between AGROFIT_QUERY and RESPONDE_AGRO_QUERY, choose RESPONDE_AGRO_QUERY.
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
                        .model("claude-sonnet-4-6")
                        .maxTokens(4096)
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
                        .maxTokens(4096)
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
