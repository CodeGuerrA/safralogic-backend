package com.safralogic.backend.modules.ai.infrastructure.agent.tools;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

import com.safralogic.backend.modules.ai.infrastructure.agent.event.Choice;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;

/**
 * Quando o nome digitado não bate com um registro só (nenhum ou vários), a ferramenta não responde com erro:
 * mostra as opções como botões no chat e deixa a pessoa escolher.
 */
public final class Choices {

    /** Quantos registros se oferecem quando nenhum bateu com o nome. */
    public static final int MAX_SUGGESTIONS = 10;

    private Choices() {
    }

    /**
     * @param matches  os registros que bateram com o nome (vazio ou mais de um)
     * @param fallback os registros do usuário a oferecer quando nenhum bateu; só é lido nesse caso
     * @param labels   os textos dos botões, na ordem das opções; o chat também os envia como mensagem ao clicar
     * @return a resposta ao modelo; sem nenhuma opção a oferecer, a ferramenta termina como recusa
     */
    public static <T> String offer(ToolCallEventBus bus, String requestId, ToolCalls.Call call, String noun,
            String typed, List<T> matches, Supplier<List<T>> fallback, Function<List<T>, List<String>> labels) {
        List<T> options = matches.isEmpty() ? fallback.get() : matches;
        if (options.isEmpty()) {
            return call.fail("Não encontrei nenhum registro de " + noun + " para '" + typed + "'. Nada foi gravado.");
        }
        bus.emitChoices(requestId, labels.apply(options).stream().map(label -> new Choice(label, label)).toList());
        return ToolReplies.choicesShown(noun, typed);
    }

    /** Rótulos prontos de um registro que não foi achado: viram botões; sem nenhum, vale o aviso. */
    public static String offerLabels(ToolCallEventBus bus, String requestId, ToolCalls.Call call, String noun,
            String typed, List<String> candidateLabels, String notFoundMessage) {
        if (candidateLabels.isEmpty()) {
            return call.fail(notFoundMessage);
        }
        return offer(bus, requestId, call, noun, typed, candidateLabels, List::of, labels -> labels);
    }

    /**
     * Talhão que não foi achado: os rótulos que o resolvedor já separou viram botões; sem nenhum, vale o aviso
     * dele.
     */
    public static String offerFields(ToolCallEventBus bus, String requestId, ToolCalls.Call call, String typed,
            List<String> candidateLabels, String notFoundMessage) {
        if (candidateLabels.isEmpty()) {
            return call.fail(notFoundMessage);
        }
        return offerLabels(bus, requestId, call, "talhão", typed, candidateLabels, notFoundMessage);
    }
}
