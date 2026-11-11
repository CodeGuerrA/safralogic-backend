package com.safralogic.backend.modules.ai.infrastructure.event;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

import org.springframework.stereotype.Component;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

/**
 * Bus de eventos para tool calls do Spring AI.
 *
 * Cada request cria um Sinks.Many registrado por requestId.
 * As tools emitem eventos via emit() (ver {@link ToolCalls}), os workers consomem via
 * {@link #streamWithToolEvents} e o bus encerra o canal no doFinally() do stream de texto.
 */
@Component
public class ToolCallEventBus {

    private final ConcurrentHashMap<String, Sinks.Many<String>> sinks = new ConcurrentHashMap<>();

    public void register(String requestId, Sinks.Many<String> sink) {
        sinks.put(requestId, sink);
    }

    public void emit(String requestId, String eventJson) {
        if (requestId == null) return;
        Sinks.Many<String> sink = sinks.get(requestId);
        if (sink != null) {
            sink.tryEmitNext(eventJson);
        }
    }

    public void complete(String requestId) {
        if (requestId == null) return;
        Sinks.Many<String> sink = sinks.remove(requestId);
        if (sink != null) {
            sink.tryEmitComplete();
        }
    }

    /**
     * O stream que todo worker de chat devolve: abre o canal de eventos das ferramentas para um
     * requestId novo, monta o texto do modelo com esse id, fecha o canal quando o texto termina e,
     * se o texto falhar, troca a falha por uma mensagem ao usuário. Eventos e texto saem juntos.
     *
     * @param textStreamFor monta o stream de texto do modelo; recebe o requestId que vai no toolContext
     * @param userMessageOnError a mensagem ao usuário no lugar da falha
     */
    public Flux<String> streamWithToolEvents(
            Function<String, Flux<String>> textStreamFor,
            Function<Throwable, String> userMessageOnError) {
        String requestId = UUID.randomUUID().toString();
        Sinks.Many<String> toolEvents = Sinks.many().unicast().onBackpressureBuffer();
        register(requestId, toolEvents);

        Flux<String> textStream = textStreamFor.apply(requestId)
                .doFinally(signal -> complete(requestId))
                .onErrorResume(e -> Flux.just(userMessageOnError.apply(e)));

        return Flux.merge(toolEvents.asFlux(), textStream);
    }
}
