package com.safralogic.backend.modules.ai.infrastructure.agent.event;

import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Fonte única do trio de eventos que o front recebe de cada ferramenta do chat:
 * {@code tool_start} ao entrar, e {@code tool_done} ou {@code tool_error} ao sair.
 *
 * <p>Regras (as mesmas que cada ferramenta tinha à mão):
 * <ul>
 *   <li>exceção da ferramenta: {@code tool_error} e a exceção segue para quem chamou;</li>
 *   <li>recusa tratada (a ferramenta devolve uma mensagem em vez de lançar): o corpo chama
 *       {@link Call#fail(Object)} e o evento é {@code tool_error};</li>
 *   <li>qualquer outro retorno: {@code tool_done}.</li>
 * </ul>
 */
public final class ToolCalls {

    private ToolCalls() {
    }

    /** Marca a chamada como recusada, para o evento final sair como {@code tool_error}. */
    public static final class Call {
        private boolean failed;

        private Call() {
        }

        /** Devolve o mesmo valor, para usar como {@code return call.fail(mensagem);}. */
        public <T> T fail(T result) {
            this.failed = true;
            return result;
        }
    }

    public static <T> T track(ToolCallEventBus bus, String requestId, String tool, Function<Call, T> body) {
        bus.emit(requestId, event("tool_start", tool));
        Call call = new Call();
        T result;
        try {
            result = body.apply(call);
        } catch (RuntimeException e) {
            bus.emit(requestId, event("tool_error", tool));
            throw e;
        }
        bus.emit(requestId, event(call.failed ? "tool_error" : "tool_done", tool));
        return result;
    }

    /** Ferramenta sem recusa tratada: {@code tool_done} ou, se lançar, {@code tool_error}. */
    public static <T> T track(ToolCallEventBus bus, String requestId, String tool, Supplier<T> body) {
        return track(bus, requestId, tool, (Call call) -> body.get());
    }

    /** Ferramenta que não devolve nada ao modelo. */
    public static void trackVoid(ToolCallEventBus bus, String requestId, String tool, Runnable body) {
        track(bus, requestId, tool, () -> {
            body.run();
            return null;
        });
    }

    private static String event(String name, String tool) {
        return "{\"event\":\"" + name + "\",\"tool\":\"" + tool + "\"}";
    }
}
