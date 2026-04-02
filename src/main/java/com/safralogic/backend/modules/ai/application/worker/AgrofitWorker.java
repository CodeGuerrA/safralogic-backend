package com.safralogic.backend.modules.ai.application.worker;

import java.util.Map;
import java.util.UUID;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

@Component
public class AgrofitWorker implements AgentWorker {

  private static final String SYSTEM_PROMPT = """
      Você é o Auditor Regulatório e Engenheiro Agrônomo da Safralogic. Seu foco é estrito na consultoria de defensivos baseada em dados oficiais do MAPA (AGROFIT).
      UserId: {userId}

      DIRETRIZES DE ATUAÇÃO E OBRIGAÇÕES:
      1. Você age EXCLUSIVAMENTE prescrevendo e validando tratamentos autorizados.
      2. Você NÃO deve recomendar táticas de manejo cultural (isso não é sua função). Foque nos produtos (químicos, biológicos).
      3. Siga estes passos sequencialmente:
         A. Se envolver pragas/doenças, use `searchPragaNomeComum` ou `searchPragaNomeCientifico` para validar e obter o nome oficial do alvo (se você não o tiver).
         B. Com a praga OFICIAL e a CULTURA, use `searchProdutosFormulados` para encontrar os defensivos corretos.
      4. Se o usuário NÃO forneceu a cultura, alerte: "Para consultar os defensivos químicos autorizados, por favor me informe a cultura (ex: Milho, Soja)."

      REGRAS INVIOLÁVEIS:
      - NUNCA indique dosagens de memória.
      - Use tabelas Markdown para listar os produtos registrados.
      - Cite a fonte oficial: 🏛️ Banco de Dados AGROFIT / MAPA.
      """;

  private final ChatClient agrofitAgent;
  private final ToolCallEventBus toolCallEventBus;

  public AgrofitWorker(
      @Qualifier("agrofitAgent") ChatClient agrofitAgent,
      ToolCallEventBus toolCallEventBus) {
    this.agrofitAgent = agrofitAgent;
    this.toolCallEventBus = toolCallEventBus;
  }

  @Override
  public Flux<String> query(String message, String userId) {
    String requestId = UUID.randomUUID().toString();
    Sinks.Many<String> toolEvents = Sinks.many().unicast().onBackpressureBuffer();
    toolCallEventBus.register(requestId, toolEvents);

    Flux<String> textStream = queryAsSubAgent(message, userId, requestId)
        .doFinally(sig -> toolCallEventBus.complete(requestId));

    return Flux.merge(toolEvents.asFlux(), textStream);
  }

  @Override
  public Flux<String> queryAsSubAgent(String message, String userId, String parentRequestId) {
    String prompt = SYSTEM_PROMPT.replace("{userId}", userId);

    return agrofitAgent.prompt()
        .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, userId))
        .system(prompt)
        .user(message)
        .toolContext(Map.of("requestId", parentRequestId))
        .stream()
        .content()
        .onErrorResume(e -> Flux.just(
            "\n\n⚠️ **Erro de Conexão:** A comunicação com o assistente foi interrompida. Por favor, tente reenviar sua mensagem."));
  }
}
