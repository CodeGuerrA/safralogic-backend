package com.safralogic.backend.modules.ai.infrastructure.agent.tools;

/**
 * Os textos que a ferramenta devolve ao MODELO depois de propor ou de mostrar opções. Existem para o
 * modelo não dizer que gravou algo que ainda espera o clique.
 */
public final class ToolReplies {

    private ToolReplies() {
    }

    /** A proposta foi guardada e o cartão de Confirmar já apareceu no chat; nada foi gravado. */
    public static String awaitingConfirmation(String what) {
        return "Proposta registrada: " + what + ". NADA foi gravado ainda: a pessoa precisa clicar em Confirmar no "
                + "cartão que apareceu no chat. Responda em uma frase curta, em português, dizendo que a proposta "
                + "está pronta para ela conferir e confirmar. NUNCA diga que foi salvo, cadastrado, alterado ou "
                + "agendado.";
    }

    /** As opções já saíram como botões no chat; a pessoa escolhe e a conversa continua. */
    public static String choicesShown(String noun, String typed) {
        String about = NameRefs.isMissing(typed) ? "" : " para '" + typed.strip() + "'";
        return "Não identifiquei um único registro de " + noun + about + ". As opções apareceram como "
                + "botões no chat. Peça, em uma frase curta, que a pessoa escolha uma. Nada foi gravado.";
    }
}
