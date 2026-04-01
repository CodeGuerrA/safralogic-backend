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
                    - PRODUCER_REGISTRATION: user wants to register, create, add, list, view or manage a producer/farmer
                    - FARM_CREATION: user wants to register, create, add or manage a farm/property/fazenda
                    - FIELD_CREATION: user wants to register, create, add, list or manage a field/talhão
                    - OPERATION_QUERY: user asks about scheduled, pending, or registered operations (agenda, operações marcadas, agendadas, cadastradas, o que está marcado, quais operações temos, minhas atividades)
                    - OPERATION_CREATION: user wants to schedule, record, add or create a new operation/activity (agende um plantio, quero marcar uma pulverização, registre uma colheita)
                    - SOIL_ANALYSIS_QUERY: user asks about soil analyses stored in the system for a specific field/talhão, or wants to extract/read data from a stored soil analysis PDF (análises de solo do talhão X, extraia os dados da análise, quais análises tem no talhão Y)
                    - AGROFIT_QUERY: user EXPLICITLY requests a list of registered products, commercial brands, active ingredients, toxicological class, or a registration number — and already knows the pest/crop combination (e.g., "quais produtos registrados para ferrugem na soja", "qual defensivo para lagarta do cartucho no milho", "marcas de glifosato", "registro do Roundup", "qual ingrediente ativo para mosca branca")
                    - AGROTERMOS_QUERY: user asks SPECIFICALLY for the definition, meaning, or concept map of an agronomic term (e.g., "o que é adubação verde", "defina lixiviação", "qual o significado de MIP", "explique o termo técnico plantio direto", "como se relaciona resistência com pragas")
                    - RESPONDE_AGRO_QUERY: user DESCRIBES a crop problem or asks for diagnosis, management advice, or general agronomic guidance — even if products may ultimately be needed (e.g., "minha soja está com manchas", "apareceram lagartas no milho o que faço", "como manejar ferrugem", "quais pragas afetam o café", "o que é falsa-medideira e como controlar", "dicas para plantio de milho")

                    RULE: When in doubt between AGROFIT_QUERY and RESPONDE_AGRO_QUERY, always choose RESPONDE_AGRO_QUERY.
                    RULE: AGROFIT_QUERY is ONLY for pure product-registry lookups where pest and crop are clearly stated.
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
        .build();
  }

}
