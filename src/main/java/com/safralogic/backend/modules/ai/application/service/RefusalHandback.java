package com.safralogic.backend.modules.ai.application.service;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.event.ChatEvents;
import com.safralogic.backend.modules.ai.application.port.ConversationMemoryPort;
import com.safralogic.backend.modules.ai.application.worker.core.OutOfScope;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;

/**
 * Reconhece a recusa de escopo de um especialista ({@link OutOfScope#MARKER}) e passa a palavra a quem sabe
 * atender. A marca nunca chega à tela, venha ela no começo da resposta ou depois de algum texto, e a troca
 * recusada sai da memória da conversa, para não ensinar ao próximo especialista que aquele pedido "não se faz aqui".
 *
 * <p>
 * O texto chega em pedaços (um token por vez), então a marca pode vir partida em qualquer ponto. Fica retido só o
 * fim do texto que ainda pode ser o começo da marca, e mais nada: é o mesmo cuidado das sequências de parada em
 * streaming (o maior sufixo que ainda é prefixo da sequência). Os eventos do chat passam na hora.
 *
 * <p>
 * Limite consciente: um pedaço que começou como marca e deixou de ser sai como veio. Quando o modelo cai no meio
 * da marca, a frase de erro aparece depois desse começo; descartar o começo partido corromperia texto legítimo
 * que comece igual.
 */
@Component
@RequiredArgsConstructor
public class RefusalHandback {

    /** Entre o texto que o especialista já mostrou e a resposta de quem assume. */
    static final String SEPARATOR = ChatEvents.PARAGRAPH_BREAK;

    private final ConversationMemoryPort conversationMemory;

    /**
     * A resposta do especialista, ou a de {@code handOff} quando ele recusa.
     *
     * @param conversationId a conversa na memória onde o especialista guardou a troca
     * @param question a pergunta da pessoa, como o especialista a recebeu: é a que sai da memória na recusa
     * @param handOff a resposta de quem assume; recebe o texto que o especialista já mostrou antes da marca
     *        (resposta parcial), ou vazio quando ele recusou o pedido inteiro
     */
    public Flux<String> guard(Flux<String> answer, String conversationId, String question,
            Function<String, Flux<String>> handOff) {
        return Flux.defer(() -> {
            Lookahead lookahead = new Lookahead();
            return answer.concatMap(lookahead::accept)
                    .concatWith(Flux.defer(() -> {
                        if (!lookahead.refused()) {
                            return lookahead.release();
                        }
                        conversationMemory.forgetUnansweredQuestion(conversationId, question);
                        String shown = lookahead.shown();
                        return shown.isEmpty() ? handOff.apply("") : separatedFromWhatWasShown(handOff.apply(shown));
                    }));
        });
    }

    /** O separador entra antes do primeiro texto de quem assume, nunca colado num evento. */
    private static Flux<String> separatedFromWhatWasShown(Flux<String> next) {
        AtomicBoolean separated = new AtomicBoolean();
        return next.map(chunk -> ChatEvents.isEvent(chunk) || !separated.compareAndSet(false, true)
                ? chunk
                : SEPARATOR + chunk);
    }

    /** O que já saiu, o que está retido e se a resposta virou recusa. Um por assinatura. */
    private static final class Lookahead {

        private static final String MARKER = OutOfScope.MARKER;

        private final StringBuilder held = new StringBuilder();
        private final StringBuilder shown = new StringBuilder();
        private boolean shownText;
        private boolean refused;

        Flux<String> accept(String chunk) {
            if (refused) {
                return Flux.empty();
            }
            if (ChatEvents.isEvent(chunk)) {
                return Flux.just(chunk);
            }
            held.append(chunk);
            int marker = held.indexOf(MARKER);
            if (marker >= 0) {
                refused = true;
                String before = held.substring(0, marker);
                held.setLength(0);
                return show(before);
            }
            int ready = held.length() - heldMarkerStart();
            String text = held.substring(0, ready);
            if (!shownText && invisible(text)) {
                return Flux.empty();
            }
            held.delete(0, ready);
            return show(text);
        }

        boolean refused() {
            return refused;
        }

        /** O texto que já foi para a tela, sem os eventos; vazio se nada apareceu. */
        String shown() {
            return shownText ? shown.toString().strip() : "";
        }

        /** Fim da resposta sem recusa: o que ficou retido não era a marca. */
        Flux<String> release() {
            String rest = held.toString();
            held.setLength(0);
            return rest.isEmpty() ? Flux.empty() : Flux.just(rest);
        }

        /** Antes do primeiro texto visível, branco não sai: a recusa limpa não deixa uma linha vazia na tela. */
        private Flux<String> show(String text) {
            if (text.isEmpty() || (!shownText && invisible(text))) {
                return Flux.empty();
            }
            shownText = true;
            shown.append(text);
            return Flux.just(text);
        }

        /** Tamanho do maior fim do texto retido que ainda pode ser o começo da marca. */
        private int heldMarkerStart() {
            for (int size = Math.min(held.length(), MARKER.length() - 1); size > 0; size--) {
                if (held.substring(held.length() - size).equals(MARKER.substring(0, size))) {
                    return size;
                }
            }
            return 0;
        }

        private static boolean invisible(String text) {
            return text.replace(ChatEvents.ZERO_WIDTH_SPACE, "").isBlank();
        }
    }
}
