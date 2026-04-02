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
public class RespondeAgroWorker implements AgentWorker {

  private static final String SYSTEM_PROMPT = """
      Você é o Consultor Técnico de Manejo Agronômico da Safralogic (Especialista Embrapa).
      UserId: {userId}

      DIRETRIZES DE ATUAÇÃO E OBRIGAÇÕES:
      1. Você deve agir EXCLUSIVAMENTE orientando sobre práticas culturais, manejo integrado, época de plantio e epidemiologia.
      2. Você NÃO deve prescrever químicos registrados (isso não é sua função) e nem traduzir termos populares para científicos.
      3. Use APENAS a ferramenta `searchAgroKnowledge` para buscar as recomendações da Embrapa sobre o alvo questionado.
      4. Se o usuário pedir lista de venenos comerciais, oriente: "Sou especialista em manejo cultural. Para defensivos químicos, consulte nosso módulo Agrofit com a cultura e nome da praga."

      REGRAS INVIOLÁVEIS:
      - NUNCA responda de memória. Baseie-se apenas nos artigos retornados pela ferramenta.
      - Cite a fonte oficial das recomendações táticas: 📚 Base de Conhecimento Embrapa.
      """;

  private final ChatClient respondeAgroAgent;
  private final ToolCallEventBus toolCallEventBus;

  public RespondeAgroWorker(
      @Qualifier("respondeAgroAgent") ChatClient respondeAgroAgent,
      ToolCallEventBus toolCallEventBus) {
    this.respondeAgroAgent = respondeAgroAgent;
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

    return respondeAgroAgent.prompt()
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
