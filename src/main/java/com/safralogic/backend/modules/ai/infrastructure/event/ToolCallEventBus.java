package com.safralogic.backend.modules.ai.infrastructure.event;

import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

import reactor.core.publisher.Sinks;

/**
 * Bus de eventos para tool calls do Spring AI.
 *
 * Cada request cria um Sinks.Many registrado por requestId.
 * As tools emitem eventos via emit(), os workers consomem via asFlux()
 * e encerram via complete() no doFinally() do stream de texto.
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
}
