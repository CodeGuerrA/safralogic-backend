package com.safralogic.backend.modules.ai.application.port;

import reactor.core.publisher.Flux;

/**
 * Guarda na memória da conversa a resposta de uma ferramenta de resposta direta: o resultado vai à pessoa sem
 * passar pelo modelo, e a memória do Spring AI não o grava no streaming. Sem isso, a conversa fica com a pergunta
 * sem resposta, e no turno seguinte o modelo refaz o pedido antigo.
 */
@FunctionalInterface
public interface DirectAnswerMemory {

    /**
     * Grava {@code shownText} como resposta do assistente quando {@code question} é a última fala da conversa e ficou
     * sem resposta. Se a resposta já está gravada (o modelo respondeu com texto), não faz nada.
     */
    void recordDirectAnswer(String conversationId, String question, String shownText);

    /** Repassa {@code answer} como veio e, quando ela termina, grava o texto mostrado ({@link #recordDirectAnswer}). */
    default Flux<String> keepingDirectAnswer(String conversationId, String question, Flux<String> answer) {
        return Flux.defer(() -> {
            StringBuilder shown = new StringBuilder();
            return answer.doOnNext(shown::append)
                    .doOnComplete(() -> recordDirectAnswer(conversationId, question, shown.toString()));
        });
    }
}
