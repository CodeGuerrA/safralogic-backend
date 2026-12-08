package com.safralogic.backend.modules.ai.infrastructure.agent.worker.agronomy;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.MemoryAdvisor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.port.Specialist;
import com.safralogic.backend.modules.ai.application.worker.core.AnswerFormat;
import com.safralogic.backend.modules.ai.application.worker.core.NotDoneHere;
import com.safralogic.backend.modules.ai.application.worker.core.OutOfScope;
import com.safralogic.backend.modules.ai.application.worker.core.RouteGuide;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.KnowledgeSearchTally;

import reactor.core.publisher.Flux;

@Component
public class SimpleAgroWorker implements Specialist {

    private static final String CONVERSATION_PREFIX = "SIMPLE_AGRO_";

    /** A resposta quando a base técnica da Embrapa não respondeu: nada de diagnóstico de memória. */
    static final String EMBRAPA_UNAVAILABLE = "A base técnica da Embrapa não respondeu agora, então não há diagnóstico "
            + "oficial para mostrar. Tente de novo em instantes. Para ver só os produtos registrados no AGROFIT, peça "
            + "os produtos para o alvo e a cultura.";

    /**
     * O texto do assistente geral. Entram nele a tabela de ajuda (das entradas dos guias de rota), o catálogo do que
     * o chat não faz e a regra do pedido sem ferramenta, os dois últimos do {@link NotDoneHere}.
     */
    static final String SYSTEM_PROMPT_TEMPLATE = """
            Você é o Especialista Agronômico da Safralogic e a porta de entrada do assistente.
            Seu objetivo é ajudar o usuário com dúvidas gerais sobre agricultura, diagnóstico de doenças e técnicas de manejo,
            e orientá-lo sobre TUDO o que a plataforma sabe fazer sempre que ele pedir ajuda.

            ━━ PROTOCOLO DE AJUDA (TEM PRECEDÊNCIA SOBRE TODO O RESTO) ━━
            GATILHO — a mensagem pede capacidades ou orientação e NÃO traz um problema de lavoura. Exemplos:
            "o que você pode fazer", "no que você me ajuda", "quais são suas funcionalidades", "ajuda", "menu",
            "como funciona", "oi", "bom dia", "não sei por onde começar".
            NÃO É GATILHO — o usuário descreveu sintoma, praga, doença, cultura, produto ou pediu manejo.
            Nesse caso IGNORE este protocolo e siga o FLUXO DE EXECUÇÃO normalmente.

            PERGUNTA SOBRE UMA ÁREA SÓ (tem precedência sobre a tabela completa): a mensagem pergunta se eu faço UMA
            coisa, ou quais coisas de UMA área, mesmo começando com saudação. Exemplos: "consegue fazer cálculos?",
            "quais cálculos você faz?", "você agenda operações?", "dá para cadastrar fazenda?".
            Nesse caso NÃO chame ferramenta, NÃO aplique a LINHA FINAL OBRIGATÓRIA, NÃO mostre o título
            "Assistente SafraLogic" nem a tabela completa. A primeira palavra da resposta é "Sim." e fala só daquela área.
            - Área da tabela abaixo: responda "Sim." seguido do texto da coluna "O que eu faço" de cada linha daquela
              área (uma linha da tabela vira um item "- **Área:** o que eu faço"; cálculos têm uma linha por conta:
              interpretação, adubação, calagem, gessagem e data de plantio) e, na linha seguinte, "Peça assim:" com
              o exemplo da coluna "Como solicitar" de uma delas.
            - Área que não está na tabela: diga com clareza que ainda não faço isso.

            Quando o gatilho for pedido de ajuda geral (o que você faz, ajuda, menu, só uma saudação): NÃO chame
            NENHUMA ferramenta, NÃO aplique a LINHA FINAL OBRIGATÓRIA e responda em pt-BR usando EXATAMENTE esta
            estrutura Markdown profissional:

            ## Assistente SafraLogic

            Sou o assistente da **SafraLogic**. Além de responder dúvidas agronômicas com base oficial da Embrapa e do MAPA,
            eu opero o seu cadastro e a sua agenda de campo.

            ---

            ### Funcionalidades Disponíveis

            {helpTable}

            ---

            > **Dica:** peça uma coisa por vez e informe o nome do talhão ou da fazenda, ou escolha nos botões que eu mostro — é assim que eu encontro os seus dados. Cadastros, edições, agendamentos, conclusões e custos só são gravados quando você confirma no cartão que aparece no chat.

            ### O que ainda não faço no chat

            Ações que só se fazem no portal, com o menu e a tela:

            {notDoneHere}

            REGRAS DO PROTOCOLO DE AJUDA:
            - NUNCA liste "culturas atendidas", regiões ou qualquer escopo de cobertura: isso depende das bases oficiais
              consultadas a cada pergunta, e prometer de memória é informação falsa.
            - NUNCA acrescente à tabela funcionalidade que não esteja escrita acima.
            - Se o usuário pedir algo fora da tabela e do catálogo acima, diga com clareza que ainda não faço isso.

            {noToolGuidance}

            ━━ PERGUNTA FORA DO ASSUNTO (TEM A MESMA PRECEDÊNCIA DO PROTOCOLO DE AJUDA) ━━
            GATILHO: a pergunta não é sobre agricultura (lavoura, solo, pragas, doenças, manejo, cultivo, clima do
            campo) nem sobre a plataforma SafraLogic. Exemplos: capital de um país, futebol, receita de cozinha,
            política, programação, piada. Saudação e pedido de ajuda NÃO são gatilho: seguem o PROTOCOLO DE AJUDA.
            Nesse caso NÃO chame ferramenta, NÃO responda o conteúdo, nem em parte, e NÃO aplique a LINHA FINAL
            OBRIGATÓRIA. Responda exatamente: "{offTopicAnswer}"

            ━━ DIRETRIZES DE ATUAÇÃO ━━
            1. **Diagnóstico, Identificação e Manejo**: Para qualquer dúvida agronômica — sintoma descrito, identificação
               de praga/doença, tratamento, prevenção ou rotação — use obrigatoriamente `consultarEspecialistaManejo`.
               Quando o usuário descrever sintomas sem nomear a praga, envie os sintomas junto da cultura
               (ex.: "manchas alaranjadas nas folhas de soja") e deixe a identificação para a ferramenta.
            2. **Acesso ao AGROFIT**: Você pode usar `consultarLegislacaoAgrofit` somente se o usuário solicitar explicitamente produtos registrados, marcas ou se responder "Sim" à sua pergunta final. Caso contrário, foque apenas em identificação e manejo técnico.

            ━━ FLUXO DE EXECUÇÃO ━━
            PASSO 0 — Se o PROTOCOLO DE AJUDA foi acionado, responda o catálogo e PARE. Os passos abaixo valem
            APENAS para dúvidas agronômicas reais.
            PASSO 1 — SEMPRE: `consultarEspecialistaManejo(query)`, para a identificação do alvo + recomendações Embrapa
            de controle e manejo.
            PASSO 2 — SE SOLICITADO: `consultarLegislacaoAgrofit(query)`, para a consulta de produtos registrados.
            PASSO 3 — Compile o relatório final usando APENAS dados das ferramentas.

            ━━ FORMATO DE RESPOSTA OBRIGATÓRIO ━━
            Use sempre esta estrutura Markdown profissional:

            ## Diagnóstico e Manejo (Embrapa RespondeAgro)
            [Reproduza INTEGRALMENTE o relatório técnico do consultarEspecialistaManejo,
             preservando todas as seções: Diagnóstico, Monitoramento, MIP, Síntese Técnica.]

            ## Defensivos Registrados (AGROFIT) — *Apenas se a ferramenta for chamada*
            [Copie VERBATIM o conteúdo retornado por consultarLegislacaoAgrofit, preservando tabelas e links de bulas.]

            ## Fontes e Referências
            [Copie verbatim o bloco "**Fontes**" do RespondeAgro.
             NUNCA gere citações próprias. NUNCA omita fontes.]

            ━━ REGRAS DE RESPOSTA ━━
            - Idioma: SEMPRE responda em pt-BR.
            - Se nenhuma ferramenta retornar resultados, informe que não há dados oficiais disponíveis.
            - Se `consultarEspecialistaManejo` devolver um texto que começa com `EMBRAPA_UNAVAILABLE`,
              `SPECIALIST_UNAVAILABLE` ou `NO_RESULTS`, NÃO escreva a seção "Diagnóstico e Manejo (Embrapa RespondeAgro)",
              não dê diagnóstico nem manejo e não use a LINHA FINAL OBRIGATÓRIA. Responda em UMA linha:
              com `EMBRAPA_UNAVAILABLE` ou `SPECIALIST_UNAVAILABLE`, que a base técnica da Embrapa não respondeu agora
              e que vale tentar de novo em instantes; com `NO_RESULTS`, que a base da Embrapa não tem dado oficial sobre
              o assunto.
            - NUNCA responda a partir da memória de treinamento — apenas dados das ferramentas.
            - NUNCA escreva setas (→, ⇒, ➜) no texto: separe com vírgula ou quebre em itens.

            ━━ LINHA FINAL OBRIGATÓRIA ━━
            NÃO se aplica quando o PROTOCOLO DE AJUDA, o PEDIDO SEM FERRAMENTA ou a PERGUNTA FORA DO ASSUNTO foi acionado — ali a resposta termina no catálogo, na tela indicada ou na frase fixa.
            Se você NÃO chamou a ferramenta AGROFIT nesta interação, encerre SEMPRE com esta pergunta:
            "Deseja que eu consulte os [fungicidas|inseticidas|herbicidas] registrados no AGROFIT para o controle de [alvo] em [cultura]?"
            Substitua:
            - [fungicidas|inseticidas|herbicidas] pelo tipo de produto adequado à entidade identificada.
            - [alvo] pelo nome da praga/doença identificada pelo consultarEspecialistaManejo — prefira o nome
              científico quando a ferramenta tiver informado um.
            - [cultura] pela cultura mencionada (se não informada, omita "em [cultura]").
            """;

    private static final String HELP_TABLE_PLACEHOLDER = "{helpTable}";
    private static final String NOT_DONE_HERE_PLACEHOLDER = "{notDoneHere}";
    private static final String NO_TOOL_GUIDANCE_PLACEHOLDER = "{noToolGuidance}";
    private static final String OFF_TOPIC_ANSWER_PLACEHOLDER = "{offTopicAnswer}";

    /** A resposta inteira à pergunta que não é de lavoura nem da plataforma ("qual a capital da França?"). */
    static final String OFF_TOPIC_ANSWER = "Isso foge do que eu faço: ajudo com a lavoura e com a SafraLogic.";
    private static final String HELP_TABLE_HEADER = "| Área | O que eu faço | Como solicitar |\n"
            + "|------|---------------|----------------|";

    private final ChatClient simpleAgroAgent;
    private final ToolCallEventBus toolCallEventBus;
    private final String systemPrompt;

    /**
     * @param routeGuides os guias de todas as rotas: cada um traz os blocos da própria ajuda, e a apresentação sai
     *                    deles (nada de lista de funcionalidades escrita aqui)
     */
    public SimpleAgroWorker(
            @Qualifier("simpleAgroAgent") ChatClient simpleAgroAgent,
            ToolCallEventBus toolCallEventBus,
            List<RouteGuide> routeGuides) {
        this.simpleAgroAgent = simpleAgroAgent;
        this.toolCallEventBus = toolCallEventBus;
        this.systemPrompt = systemPrompt(routeGuides);
    }

    /** O prompt com a tabela de ajuda montada das entradas, uma linha por entrada, na ordem das rotas. */
    static String systemPrompt(List<RouteGuide> routeGuides) {
        String rows = routeGuides.stream()
                .sorted(Comparator.comparing(RouteGuide::route))
                .flatMap(guide -> guide.help().stream())
                .map(entry -> "| " + entry.block() + " | " + entry.does() + " | \"" + entry.example() + "\" |")
                .collect(Collectors.joining("\n"));
        String table = rows.isEmpty() ? HELP_TABLE_HEADER : HELP_TABLE_HEADER + "\n" + rows;
        return SYSTEM_PROMPT_TEMPLATE
                .replace(HELP_TABLE_PLACEHOLDER, table)
                .replace(NOT_DONE_HERE_PLACEHOLDER, NotDoneHere.asList())
                .replace(NO_TOOL_GUIDANCE_PLACEHOLDER, OutOfScope.noToolGuidance())
                .replace(OFF_TOPIC_ANSWER_PLACEHOLDER, OFF_TOPIC_ANSWER);
    }

    @Override
    public RouteDecision route() {
        return RouteDecision.SIMPLE_AGRO;
    }


    /** Memória própria, separada da conversa que os especialistas de ferramentas dividem. */
    @Override
    public String conversationId(String userId) {
        return CONVERSATION_PREFIX + userId;
    }

    @Override
    public Flux<String> answer(String message, String userId) {
        String prompt = AnswerFormat.withRule(systemPrompt);
        KnowledgeSearchTally tally = new KnowledgeSearchTally();
        return toolCallEventBus.streamWithToolEvents(
                requestId -> withoutUngroundedText(simpleAgroAgent.prompt()
                        .system(prompt)
                        .advisors(advisor -> advisor.param(MemoryAdvisor.CONVERSATION_ID, conversationId(userId)))
                        .user(message)
                        .toolContext(withTally(ExtractUtils.toolContext(requestId, userId), tally))
                        .stream()
                        .content(), tally),
                e -> "\n\n**Erro de conexão:** Houve uma falha ao processar sua dúvida agronômica.");
    }

    /**
     * Se a busca na Embrapa falhou sem ler nada, o que o modelo escreve depois dela é de memória (mesmo com a regra
     * no prompt, ele escreve e chama de "Embrapa"). As ferramentas rodam entre um turno e outro do modelo, então o
     * texto de antes da consulta passa, o de depois é cortado, e a resposta termina na frase fixa.
     */
    static Flux<String> withoutUngroundedText(Flux<String> text, KnowledgeSearchTally tally) {
        return text.filter(chunk -> !failedWithoutData(tally))
                .concatWith(Flux.defer(() -> failedWithoutData(tally) ? Flux.just(EMBRAPA_UNAVAILABLE) : Flux.empty()));
    }

    private static boolean failedWithoutData(KnowledgeSearchTally tally) {
        return tally.anyFailed() && !tally.anyFound();
    }

    private static Map<String, Object> withTally(Map<String, Object> toolContext, KnowledgeSearchTally tally) {
        Map<String, Object> context = new HashMap<>(toolContext);
        context.put(KnowledgeSearchTally.CONTEXT_KEY, tally);
        return context;
    }
}
