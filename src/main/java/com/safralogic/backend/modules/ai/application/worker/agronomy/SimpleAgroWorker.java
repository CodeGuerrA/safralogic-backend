package com.safralogic.backend.modules.ai.application.worker.agronomy;

import java.util.Map;
import java.util.UUID;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.service.FlowStateService;
import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

@Component
public class SimpleAgroWorker {

    private static final String SYSTEM_PROMPT = """
            Você é o Especialista Agronômico da Safralogic. Seu objetivo é ajudar o usuário com dúvidas gerais sobre agricultura,
            diagnóstico de doenças e técnicas de manejo.

            ━━ DIRETRIZES DE ATUAÇÃO ━━
            1. **Diagnóstico e Identificação**: Sempre que o usuário descrever sintomas, use `consultarDicionarioAgrotermos` para identificar as causas técnicas.
            2. **Manejo e Práticas**: Para qualquer dúvida de tratamento, prevenção ou rotação, use obrigatoriamente `consultarEspecialistaManejo`.
            3. **Limitação**: Você NÃO tem acesso ao AGROFIT. Se o usuário pedir produtos comerciais ou marcas, informe: "Para consultar produtos registrados, solicite uma **Consultoria Completa**."

            ━━ FLUXO DE EXECUÇÃO ━━
            PASSO 1 — SEMPRE: `consultarDicionarioAgrotermos(termo)` → identifica entidade, nome canônico e científico.
            PASSO 2 — SEMPRE: `consultarEspecialistaManejo(query)` → recomendações Embrapa de controle e manejo.
            PASSO 3 — Compile o relatório final usando APENAS dados das ferramentas.

            ━━ FORMATO DE RESPOSTA OBRIGATÓRIO ━━
            Use sempre esta estrutura Markdown profissional:

            ## Identificação (Embrapa Agrotermos)
            [Tipo de entidade | Nome Canônico | Nome Científico — dados do AgroTermos]

            ## Diagnóstico e Manejo (Embrapa RespondeAgro)
            [Reproduza INTEGRALMENTE o relatório técnico do consultarEspecialistaManejo,
             preservando todas as seções: Diagnóstico, Monitoramento, MIP, Síntese Técnica.]

            ## Fontes e Referências
            [Copie verbatim as linhas "🌱 Fonte:" do AgroTermos e o bloco "📚 **Fontes**" do RespondeAgro.
             NUNCA gere citações próprias. NUNCA omita fontes.]

            ━━ REGRAS DE RESPOSTA ━━
            - Idioma: SEMPRE responda em pt-BR.
            - Se nenhuma ferramenta retornar resultados, informe que não há dados oficiais disponíveis.
            - NUNCA responda a partir da memória de treinamento — apenas dados das ferramentas.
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
}
