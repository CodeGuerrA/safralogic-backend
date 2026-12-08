package com.safralogic.backend.modules.ai.application.worker.core;

/**
 * Recusa de escopo dos agentes de ferramentas. Em vez de uma frase pronta (que o modelo reescrevia e que deixava a
 * pessoa sem resposta), o agente devolve só a marca; o servidor a reconhece, nunca a mostra e repassa o pedido ao
 * especialista certo. Quando só uma parte do pedido é dele, ele responde essa parte e fecha com a marca: o texto já
 * mostrado fica na tela ({@code RefusalHandback}) e o resto passa ao especialista certo.
 */
public final class OutOfScope {

    public static final String MARKER = "[[FORA_DO_ESCOPO]]";

    /** Como começa a resposta a uma ação que só se faz no portal, no especialista e no assistente geral. */
    static final String NOT_DONE_HERE_OPENING = "Isso eu não faço pelo chat.";

    /**
     * A regra que cada agente de escopo fechado põe no prompt, no lugar da antiga frase de recusa. A ação do catálogo
     * {@link NotDoneHere} o próprio especialista responde com a tela: se ele escrevesse a recusa antes da marca, o
     * servidor a tomaria por resposta parcial e o assistente geral, que aponta a tela, não entraria ("entre em contato
     * com o suporte", 07/12).
     */
    public static final String RULE = "Scope: answer only what your tools can answer. "
            + "Portal-only actions: if the request (or a part of it) is one of the actions listed below, which the "
            + "chat never does, answer that part yourself in at most two sentences in pt-BR, without exclamation: "
            + "start with \"" + NOT_DONE_HERE_OPENING + "\" and say on which screen and with which button it is done, "
            + "with the path in backticks, using only the line that matches the request. Never send the person to "
            + "support (\"suporte\") or to anyone else. Portal-only actions:\n" + NotDoneHere.asList() + "\n"
            + "If the request has several parts, call the tools for the parts you have a tool for and answer those parts. "
            + "For any other part you have no tool for, NEVER write a refusal, an apology, \"fora do meu escopo\", "
            + "\"não posso\" or \"entre em contato com o especialista\": say nothing about it in the text, and never say "
            + "that the part was passed on (no \"encaminhei\", no \"o especialista responsável\"); end your reply "
            + "with " + MARKER + " on its own line, so the server hands the rest to the right specialist. "
            + "If NO part of the request is yours (outside your scope, or an action you have no tool for that is not "
            + "a portal-only action), "
            + "reply with exactly " + MARKER + " and nothing else: no apology, no explanation, no other text. "
            + "The server hands the request to the right specialist.";

    /** Onde a regra entra no texto do prompt. */
    public static final String PLACEHOLDER = "{outOfScopeRule}";

    private OutOfScope() {
    }

    /**
     * A regra do assistente geral para o pedido de uma ação que nenhuma ferramenta cobre (o repasse chega até ele
     * quando os especialistas recusam): diz que o chat não faz e aponta a tela do portal, do catálogo
     * {@link NotDoneHere}, em vez de buscar a resposta na base da Embrapa, que só responde dúvida de lavoura.
     */
    public static String noToolGuidance() {
        return """
                ━━ PEDIDO SEM FERRAMENTA (TEM A MESMA PRECEDÊNCIA DO PROTOCOLO DE AJUDA) ━━
                GATILHO: a pessoa pede uma AÇÃO no sistema que está na lista abaixo (excluir, lançar a colheita, \
                gerar relatório, mudar dado de conta e parecidos), não uma dúvida de lavoura.
                Nesse caso NÃO chame `consultarEspecialistaManejo` nem `consultarLegislacaoAgrofit`: a base da \
                Embrapa responde dúvida agronômica, nunca ação do portal. NÃO aplique a LINHA FINAL OBRIGATÓRIA.
                Responda em pt-BR, em até duas frases, sem exclamação: comece por "%s" e \
                diga em que tela e com qual botão se faz, com o caminho entre crases. Use só a linha da lista que \
                corresponde ao pedido.

                Ações que só se fazem no portal:
                %s""".formatted(NOT_DONE_HERE_OPENING, NotDoneHere.asList());
    }

    /** O prompt com a regra no lugar do marcador. */
    public static String withRule(String prompt) {
        return prompt.replace(PLACEHOLDER, RULE);
    }
}
