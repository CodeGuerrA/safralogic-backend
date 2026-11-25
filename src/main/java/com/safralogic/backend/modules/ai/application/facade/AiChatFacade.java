package com.safralogic.backend.modules.ai.application.facade;

import reactor.core.publisher.Flux;

/**
 * Entrada do chat do assistente para a borda. O controlador fala só com esta fachada e não conhece quem roteia a
 * mensagem nem quem guarda a tarefa em espera.
 */
public interface AiChatFacade {

    /** A resposta em pedaços (texto e eventos) a uma mensagem, ou a um anexo, da pessoa. */
    Flux<String> sendMessage(String message, String fileBase64, String mimeType, String userId);

    /** O botão "Retomar": devolve a tarefa em espera ao especialista dela, ou diz que expirou. */
    Flux<String> resume(String userId);

    /** O botão "Descartar": esquece a tarefa em espera. */
    Flux<String> discard(String userId);
}
