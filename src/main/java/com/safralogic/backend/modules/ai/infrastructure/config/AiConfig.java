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
        .maxMessages(8)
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
                    - ORCHESTRATOR_QUERY: (HIGH PRIORITY) User asks about pests, diseases, crops, management, diagnosis, or products. Use this for ANY question that mentions a plant AND a problem, or asks for more than one thing (e.g., "what is X and how to treat").
                    - PRODUCER_REGISTRATION: user wants to register, create, add, list, view or manage a producer/farmer.
                    - FARM_CREATION: user wants to register, create, add or manage a farm/property/fazenda.
                    - FIELD_CREATION: user wants to register, create, add, list or manage a field/talhão.
                    - OPERATION_QUERY: user asks about scheduled operations.
                    - OPERATION_CREATION: user wants to schedule a new operation.
                    - SOIL_ANALYSIS_QUERY: user asks about soil analyses.
                    - AGROFIT_QUERY: user asks ONLY for a specific product registration number or a simple list of brands for a known active ingredient.
                    - AGROTERMOS_QUERY: user asks ONLY for the dictionary definition of a single technical term.
                    - RESPONDE_AGRO_QUERY: user asks a very simple, single-topic general agronomic question that does NOT involve specific pests or products.

                    RULE: If a PEST/DISEASE and a CROP are both mentioned, it MUST be ORCHESTRATOR_QUERY.
                    RULE: If the user asks for "management", "control", or "treatment", it MUST be ORCHESTRATOR_QUERY.
                    RULE: When in doubt, prefer ORCHESTRATOR_QUERY over specialist queries.
                """)
        .build();
  }

  @Bean
  public ChatClient agroTermosAgent(
      ChatClient.Builder builder,
      AgroTermosTools agroTermosTools) {
    return builder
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
        .defaultTools(agrofitTools)
        .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory()).build())
        .build();
  }

  @Bean
  public ChatClient respondeAgroAgent(
      ChatClient.Builder builder,
      RespondeAgroApiTools respondeAgroApiTools) {
    return builder
        .defaultTools(respondeAgroApiTools)
        .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory()).build())
        .build();
  }

  @Bean
  public ChatClient orchestratorAgent(
      ChatClient.Builder builder,
      OrchestratorTools orchestratorTools) {
    return builder
        .defaultTools(orchestratorTools)
        .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory()).build())
        .defaultOptions(AnthropicChatOptions.builder()
            .model("claude-sonnet-4-20250514")
            .temperature(0.0)
            .maxTokens(8192)
            .build())
        .build();
  }

}
