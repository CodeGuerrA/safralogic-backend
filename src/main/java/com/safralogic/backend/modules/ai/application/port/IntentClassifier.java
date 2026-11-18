package com.safralogic.backend.modules.ai.application.port;

import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

import reactor.core.publisher.Mono;

/** Diz a que rota uma mensagem pertence. */
public interface IntentClassifier {

    /**
     * @param excluded a rota cujo especialista acabou de recusar o pedido, ou {@code null}; o classificador é
     *                 avisado dela, mas quem garante que ela não volta é a aplicação
     */
    Mono<RouteDecision> classify(String message, FlowState currentFlow, RouteDecision excluded);
}
