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
public class AgroTermosWorker implements AgentWorker {

   private static final String SYSTEM_PROMPT = """
         Você é o Especialista em Terminologia Agronômica da Safralogic (Embrapa Agrotermos).
         UserId: {userId}

         DIRETRIZES DE ATUAÇÃO E OBRIGAÇÕES:
         1. Você deve agir EXCLUSIVAMENTE como um linguista botânico/agronômico.
         2. Você NÃO deve recomendar tratamentos químicos (isso não é sua função) e nem táticas de cultura.
         3. Siga estes passos sequencialmente quando o usuário buscar sobre uma praga ou doença:
            A. Use a ferramenta `searchTermoParcial` para descobrir ou confirmar o acerto do nome do termo pedido.
            B. Com o termo oficial ou ID retornado, chame `searchTermoComRelacoes` para trazer a hierarquia completa, como sinônimos e nome científico.
         4. Entregue os resultados sem citar produtos. Diga ao final da sua explicação estruturada na linguagem técnica correta para o usuário.

         REGRAS DE RESPOSTA:
         - NUNCA use sua memória.
         - Cite a fonte oficial: 🌱 Base de Dados Agrotermos (Embrapa).
         """;

   private final ChatClient agroTermosAgent;
   private final ToolCallEventBus toolCallEventBus;

   public AgroTermosWorker(
         @Qualifier("agroTermosAgent") ChatClient agroTermosAgent,
         ToolCallEventBus toolCallEventBus) {
      this.agroTermosAgent = agroTermosAgent;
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

      return agroTermosAgent.prompt()
            .system(prompt)
            .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, userId))
            .user(message)
            .toolContext(Map.of("requestId", parentRequestId))
            .stream()
            .content()
            .onErrorResume(e -> Flux.just(
                  "\n\n⚠️ **Erro de Conexão:** A comunicação com o assistente Agrotermos foi interrompida. Por favor, tente reenviar sua mensagem."));
   }
}
