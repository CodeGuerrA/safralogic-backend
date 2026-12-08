package com.safralogic.backend.modules.ai.infrastructure.agent.event;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.Supplier;

import org.springframework.stereotype.Component;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import com.safralogic.backend.modules.ai.application.event.ChatEvents;
import com.safralogic.backend.modules.ai.domain.model.PendingAction;

import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;
import reactor.core.publisher.Sinks.EmitFailureHandler;

/**
 * Bus de eventos para tool calls do Spring AI.
 *
 * Cada request cria um Sinks.Many registrado por requestId.
 * As tools emitem eventos via emit() (ver {@link ToolCalls}) e o texto do modelo entra no mesmo canal; os workers
 * consomem via {@link #streamWithToolEvents} e o bus encerra o canal quando o texto termina ou o consumidor cancela.
 */
@Component
public class ToolCallEventBus {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** Quanto uma emissão espera a vez quando outra thread está emitindo no mesmo canal (o mínimo útil é 100 ms). */
    private static final Duration SERIALIZATION_WAIT = Duration.ofSeconds(1);

    private final ConcurrentHashMap<String, Sinks.Many<String>> sinks = new ConcurrentHashMap<>();

    /** O que a requisição já fez: mostrou o cartão de Confirmar ou terminou. Ausente = ainda sem proposta. */
    private enum RequestState {
        PROPOSED, FINISHED
    }

    /** Resultado de {@link #submit}: o cartão apareceu, a conversa já tinha terminado ou já havia um cartão. */
    public enum Submission {
        SHOWN, ENDED, ALREADY_MADE
    }

    /**
     * Uma entrada por requisição, sempre alterada com {@code compute}: propor e encerrar são atômicos sobre o
     * mesmo requestId, então uma proposta nunca é guardada nem emitida depois do fim da conversa (ela trocaria a
     * ação anterior da pessoa sem cartão na tela). Some sozinho, para não crescer.
     */
    private final Cache<String, RequestState> requests = Caffeine.newBuilder()
            .expireAfterWrite(PendingAction.VALIDITY).maximumSize(10_000).build();

    /**
     * {@code {"event":"pending_action","id","type","summary":[...],"link","expiresAt","requiredInput"}}: o cartão de
     * Confirmar. {@code requiredInput} diz o que o cartão pede para digitar ({@code "DOCUMENT"}: o campo do CPF/CNPJ,
     * mandado no corpo do confirmar) ou {@code null} quando o clique basta.
     */
    private record PendingActionEvent(String event, String id, String type, List<String> summary, String link,
            String expiresAt, String requiredInput) {
    }

    /** {@code {"event":"choices","items":[{"label","value","detail"?}]}}: os botões de escolha ({@code detail} só quando há). */
    private record ChoicesEvent(String event, List<Choice> items) {
    }

    public void register(String requestId, Sinks.Many<String> sink) {
        sinks.put(requestId, sink);
    }

    public void emit(String requestId, String eventJson) {
        if (requestId == null) return;
        Sinks.Many<String> sink = sinks.get(requestId);
        if (sink != null) {
            push(sink, eventJson);
        }
    }

    /**
     * Emite serializado: duas threads no mesmo canal (ferramentas em paralelo) esperam a vez em vez de o Reactor
     * recusar a segunda com {@code FAIL_NON_SERIALIZED} e o evento se perder. Uma instância do tratador por chamada,
     * como o Reactor pede.
     */
    private static void push(Sinks.Many<String> sink, String chunk) {
        sink.emitNext(chunk, EmitFailureHandler.busyLooping(SERIALIZATION_WAIT));
    }

    /**
     * Guarda a proposta e mostra o cartão no chat, tudo ou nada: sob a trava da requisição, só se ela ainda não
     * terminou e ainda não mostrou um cartão. Nada foi gravado no sistema; só a ação ficou esperando o clique.
     *
     * @param propose guarda a ação (ex.: {@code PendingActionService.propose}); só roda se a requisição aceita
     */
    public Submission submit(String requestId, Supplier<PendingAction> propose) {
        if (requestId == null) {
            propose.get();
            return Submission.SHOWN;
        }
        AtomicReference<Submission> outcome = new AtomicReference<>(Submission.SHOWN);
        requests.asMap().compute(requestId, (id, state) -> {
            if (state == RequestState.FINISHED) {
                outcome.set(Submission.ENDED);
                return state;
            }
            if (state == RequestState.PROPOSED) {
                outcome.set(Submission.ALREADY_MADE);
                return state;
            }
            PendingAction action = propose.get();
            emit(id, toJson(new PendingActionEvent("pending_action", action.id().toString(), action.type().name(),
                    action.summaryLines(), action.link(), action.expiresAt().toString(),
                    action.requiredInput() == null ? null : action.requiredInput().name())));
            return RequestState.PROPOSED;
        });
        return outcome.get();
    }

    /** Esta requisição já mostrou um cartão de Confirmar? Um segundo mataria o primeiro (uma ação por pessoa). */
    public boolean proposalAlreadyMade(String requestId) {
        return requestId != null && requests.getIfPresent(requestId) == RequestState.PROPOSED;
    }

    /** A requisição já terminou: nenhuma proposta nova vale. */
    public boolean isFinished(String requestId) {
        return requestId != null && requests.getIfPresent(requestId) == RequestState.FINISHED;
    }

    /** Mostra as opções quando o nome digitado não bate com um registro só. */
    public void emitChoices(String requestId, List<Choice> items) {
        emit(requestId, toJson(new ChoicesEvent("choices", items)));
    }

    private static String toJson(Object event) {
        try {
            return JSON.writeValueAsString(event);
        } catch (JacksonException e) {
            throw new IllegalStateException("Evento do chat não serializável", e);
        }
    }

    public void complete(String requestId) {
        if (requestId == null) return;
        requests.asMap().compute(requestId, (id, state) -> RequestState.FINISHED);
        Sinks.Many<String> sink = sinks.remove(requestId);
        if (sink != null) {
            sink.emitComplete(EmitFailureHandler.busyLooping(SERIALIZATION_WAIT));
        }
    }

    /**
     * O stream que todo worker de chat devolve: abre o canal de eventos das ferramentas para um
     * requestId novo, monta o texto do modelo com esse id, fecha o canal quando o texto termina e,
     * se o texto falhar, troca a falha por uma mensagem ao usuário. Eventos e texto saem juntos.
     *
     * <p>
     * O Spring AI repassa o texto de cada turno do modelo cru, sem separador: o que o modelo diz antes de uma
     * ferramenta colaria no que diz depois dela. Por isso, depois que um evento passa, o próximo trecho de texto
     * ganha {@link ChatEvents#PARAGRAPH_BREAK} na frente se, e só se, já saiu texto antes, o último texto não
     * termina em espaço em branco e o novo não começa com um. Trecho vazio não muda nada; evento nunca recebe
     * separador. O estado é de cada assinatura.
     *
     * @param textStreamFor monta o stream de texto do modelo; recebe o requestId que vai no toolContext
     * @param userMessageOnError a mensagem ao usuário no lugar da falha
     */
    public Flux<String> streamWithToolEvents(
            Function<String, Flux<String>> textStreamFor,
            Function<Throwable, String> userMessageOnError) {
        String requestId = UUID.randomUUID().toString();
        Sinks.Many<String> channel = Sinks.many().unicast().onBackpressureBuffer();
        register(requestId, channel);

        Flux<String> text = ModelText.safe(textStreamFor.apply(requestId))
                .onErrorResume(e -> Flux.just(userMessageOnError.apply(e)));

        // Um canal só: o texto e os eventos das ferramentas entram nele na ordem em que acontecem (o texto de antes
        // da ferramenta já foi emitido quando ela emite), então a ordem vale por construção. Um merge de duas
        // fontes drena cada fila por vez e deixava o evento passar na frente do texto que veio antes.
        Flux<String> ordered = Flux.<String>defer(() -> {
            Disposable model = text.subscribe(chunk -> push(channel, chunk), e -> complete(requestId),
                    () -> complete(requestId));
            return channel.asFlux().doOnCancel(() -> {
                model.dispose();
                complete(requestId);
            });
        });
        return withTurnBreaks(withoutToolAnnouncement(ordered));
    }

    /** Até este tamanho, o começo da resposta fica guardado: pode ser só o anúncio de uma ferramenta. */
    static final int ANNOUNCEMENT_LIMIT = 280;

    /**
     * O modelo costuma anunciar a consulta antes de chamar a ferramenta ("Vou consultar a Embrapa e o AGROFIT!"), e o
     * anúncio pode prometer o que não acontece (18/11/2026: anunciou a Embrapa e só consultou o AGROFIT). Durante o
     * stream não dá para saber se o texto é anúncio até a ferramenta aparecer, e pedir no prompt não basta. Então o
     * começo do texto fica guardado: se uma ferramenta começa antes de ele chegar a {@link #ANNOUNCEMENT_LIMIT}
     * caracteres, era anúncio e sai da resposta; se passa do limite ou a resposta termina sem ferramenta, ele sai
     * inteiro. Resposta longa sem ferramenta (a ajuda) continua chegando aos poucos depois do começo.
     *
     * <p>
     * O texto guardado vem de vários pedaços; juntos, eles poderiam formar um evento, então saem por
     * {@link ChatEvents#asText}. O estado é de cada assinatura.
     */
    static Flux<String> withoutToolAnnouncement(Flux<String> textAndEvents) {
        return Flux.defer(() -> {
            HeldOpening opening = new HeldOpening();
            return textAndEvents.concatMap(opening::apply).concatWith(Flux.defer(opening::release));
        });
    }

    /** O começo da resposta, guardado até se saber se é anúncio de ferramenta. Um por assinatura. */
    private static final class HeldOpening {

        private final StringBuilder held = new StringBuilder();
        private boolean holding = true;

        Flux<String> apply(String chunk) {
            if (!holding) {
                return Flux.just(chunk);
            }
            if (ChatEvents.isEvent(chunk)) {
                holding = false;
                held.setLength(0);
                return Flux.just(chunk);
            }
            held.append(chunk);
            return held.length() < ANNOUNCEMENT_LIMIT ? Flux.empty() : release();
        }

        Flux<String> release() {
            holding = false;
            if (held.isEmpty()) {
                return Flux.empty();
            }
            String text = ChatEvents.asText(held.toString());
            held.setLength(0);
            return Flux.just(text);
        }
    }

    /** A regra do separador entre turnos (ver {@link #streamWithToolEvents}), com estado novo a cada inscrição. */
    static Flux<String> withTurnBreaks(Flux<String> textAndEvents) {
        return Flux.defer(() -> {
            TurnBreaks breaks = new TurnBreaks();
            return textAndEvents.map(breaks::apply);
        });
    }

    /** Onde a resposta está: se já saiu texto, como ele terminou e se um evento passou desde então. Um por assinatura. */
    private static final class TurnBreaks {

        private boolean lastTextEndsInWhitespace = true;
        private boolean anyText;
        private boolean eventSinceText;

        String apply(String chunk) {
            if (ChatEvents.isEvent(chunk)) {
                eventSinceText = true;
                return chunk;
            }
            if (chunk == null || chunk.isEmpty()) {
                return chunk;
            }
            boolean needsBreak = eventSinceText && anyText && !lastTextEndsInWhitespace
                    && !Character.isWhitespace(chunk.charAt(0));
            anyText = true;
            eventSinceText = false;
            lastTextEndsInWhitespace = Character.isWhitespace(chunk.charAt(chunk.length() - 1));
            return needsBreak ? ChatEvents.PARAGRAPH_BREAK + chunk : chunk;
        }
    }
}
