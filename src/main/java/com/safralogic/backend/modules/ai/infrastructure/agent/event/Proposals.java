package com.safralogic.backend.modules.ai.infrastructure.agent.event;

import java.util.function.Supplier;

import com.safralogic.backend.modules.ai.domain.model.PendingAction;

/**
 * Uma proposta por vez: cada pessoa tem uma ação esperando, e a segunda trocaria a primeira, deixando o cartão
 * dela morto na tela. A segunda proposta da mesma requisição é recusada antes de tocar em qualquer dado.
 */
public final class Proposals {

    public static final String ONE_AT_A_TIME = "Uma alteração por vez: peça para a pessoa confirmar ou cancelar "
            + "esta antes da próxima.";

    public static final String REQUEST_ENDED = "A conversa foi encerrada: nada foi proposto.";

    private Proposals() {
    }

    /** A recusa (a ferramenta devolve este texto e termina como erro), ou nulo se pode propor. */
    public static String refuseSecond(ToolCallEventBus bus, String requestId, ToolCalls.Call call) {
        if (bus.isFinished(requestId)) {
            return call.fail(REQUEST_ENDED);
        }
        return bus.proposalAlreadyMade(requestId) ? call.fail(ONE_AT_A_TIME) : null;
    }

    /**
     * Guarda a proposta e mostra o cartão, atomicamente com o fim da conversa. Devolve a recusa (a ferramenta
     * devolve este texto e termina como erro), ou nulo se o cartão foi mostrado.
     */
    public static String submit(ToolCallEventBus bus, String requestId, ToolCalls.Call call,
            Supplier<PendingAction> propose) {
        return switch (bus.submit(requestId, propose)) {
            case SHOWN -> null;
            case ENDED -> call.fail(REQUEST_ENDED);
            case ALREADY_MADE -> call.fail(ONE_AT_A_TIME);
        };
    }
}
