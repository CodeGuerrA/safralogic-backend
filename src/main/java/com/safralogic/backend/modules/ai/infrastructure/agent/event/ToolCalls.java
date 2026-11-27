package com.safralogic.backend.modules.ai.infrastructure.agent.event;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

import tools.jackson.databind.json.JsonMapper;

/**
 * Fonte única do trio de eventos que o front recebe de cada ferramenta do chat:
 * {@code tool_start} ao entrar, e {@code tool_done} ou {@code tool_error} ao sair.
 *
 * <p>Os três levam os mesmos campos: {@code tool}, {@code label}, {@code loading} e {@code icon}.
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

    private static final JsonMapper JSON = JsonMapper.builder().build();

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

    public static <T> T track(ToolCallEventBus bus, String requestId, AssistantTool tool, Function<Call, T> body) {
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
    public static <T> T track(ToolCallEventBus bus, String requestId, AssistantTool tool, Supplier<T> body) {
        return track(bus, requestId, tool, (Call call) -> body.get());
    }

    /** Ferramenta que não devolve nada ao modelo. */
    public static void trackVoid(ToolCallEventBus bus, String requestId, AssistantTool tool, Runnable body) {
        track(bus, requestId, tool, () -> {
            body.run();
            return null;
        });
    }

    /**
     * {@code tool} segue sendo o nome técnico (quem já lia só ele não quebra); {@code label}, {@code loading} e
     * {@code icon} são o que o cartão mostra. Montado com o mapper: o texto tem acento e reticências.
     */
    public static String event(String name, AssistantTool tool) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("event", name);
        fields.put("tool", tool.toolName());
        fields.put("label", tool.label());
        fields.put("loading", tool.loading());
        fields.put("icon", tool.icon());
        return JSON.writeValueAsString(fields);
    }
}
