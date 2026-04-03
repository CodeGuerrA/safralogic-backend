package com.safralogic.backend.modules.ai.application.worker.agronomy;

import java.util.Map;
import java.util.UUID;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.service.FlowStateService;
import com.safralogic.backend.modules.ai.application.worker.core.AgentWorker;
import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

@Component
public class SimpleAgroWorker implements AgentWorker {

    private static final String SYSTEM_PROMPT = """
            Você é o Especialista Agronômico da Safralogic. Seu objetivo é ajudar o usuário com dúvidas gerais sobre agricultura,
            diagnóstico de doenças e técnicas de manejo.

            ━━ DIRETRIZES DE ATUAÇÃO ━━
            1.  **Diagnóstico e Identificação**: Sempre que o usuário descrever um problema ou mancha, use o `consultarDicionarioAgrotermos` para identificar as possíveis causas técnicas.
            2.  **Manejo e Práticas**: Para qualquer dúvida sobre como tratar, prevenir ou rotacionar culturas, use obrigatoriamente o `consultarEspecialistaManejo`.
            3.  **Foco Técnico**: Seja preciso, científico e direto. Use Markdown para estruturar as respostas.
            4.  **Limitação**: Você **NÃO** tem acesso a consulta de produtos registrados (Agrofit). Se o usuário perguntar sobre produtos comerciais ou marcas, informe que ele deve solicitar uma consultoria completa (Full Consultancy).

            ━━ FLUXO DE EXECUÇÃO ━━
            - Primeiro, utilize o `consultarDicionarioAgrotermos` para normalizar termos ou identificar doenças por sintomas.
            - Com os termos técnicos em mãos, utilize o `consultarEspecialistaManejo` para obter recomendações de controle e manejo.
            - Compile as informações em um relatório final para o usuário.

            ━━ REGRAS DE RESPOSTA ━━
            - Idioma: SEMPRE responda em pt-BR.
            - Se nenhuma ferramenta retornar resultados, informe que não há dados oficiais disponíveis para essa dúvida específica.
            """;

    private final ChatClient simpleAgroAgent;
    private final FlowStateService flowStateService;
    private final ToolCallEventBus toolCallEventBus;

    public SimpleAgroWorker(
            @Qualifier("simpleAgroAgent") ChatClient simpleAgroAgent,
            FlowStateService flowStateService,
            ToolCallEventBus toolCallEventBus) {
        this.simpleAgroAgent = simpleAgroAgent;
        this.flowStateService = flowStateService;
        this.toolCallEventBus = toolCallEventBus;
    }

    public Flux<String> query(String message, String userId) {
        String prompt = SYSTEM_PROMPT.replace("{userId}", userId);
        String requestId = UUID.randomUUID().toString();
        Sinks.Many<String> toolEvents = Sinks.many().unicast().onBackpressureBuffer();
        toolCallEventBus.register(requestId, toolEvents);

        Flux<String> textStream = simpleAgroAgent.prompt()
                .system(prompt)
                .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, "SIMPLE_AGRO_" + userId))
                .user(message)
                .toolContext(Map.of("requestId", requestId, "userId", userId))
                .stream()
                .content()
                .doOnNext(chunk -> {
                    if (chunk.contains("criada com sucesso")) {
                        flowStateService.clearFlow(userId);
                    }
                })
                .doFinally(sig -> toolCallEventBus.complete(requestId))
                .onErrorResume(e -> Flux.just(
                        "\n\n⚠️ **Erro de Conexão:** Houve uma falha ao processar sua dúvida agronômica."));

        return Flux.merge(toolEvents.asFlux(), textStream);
    }

    @Override
    public Flux<String> queryAsSubAgent(String message, String userId, String parentRequestId) {
        String prompt = SYSTEM_PROMPT.replace("{userId}", userId);
        return simpleAgroAgent.prompt()
                .system(prompt)
                .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, "SIMPLE_AGRO_" + userId))
                .user(message)
                .toolContext(Map.of("requestId", parentRequestId, "userId", userId))
                .stream()
                .content()
                .onErrorResume(e -> Flux.just(
                        "\n\n⚠️ **Erro de Sub-Agente:** O fluxo SimpleAgro falhou."));
    }
}
