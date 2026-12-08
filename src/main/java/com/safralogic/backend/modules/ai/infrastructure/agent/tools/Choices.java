package com.safralogic.backend.modules.ai.infrastructure.agent.tools;

import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.Supplier;

import com.safralogic.backend.modules.ai.infrastructure.agent.event.Choice;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;

/**
 * Quando o nome digitado não bate com um registro só (nenhum ou vários), ou a pessoa não disse nenhum, a
 * ferramenta não responde com erro: mostra as opções como botões no chat e deixa a pessoa escolher.
 *
 * <p>
 * O clique envia o PEDIDO INTEIRO, não só o rótulo: cada chamador diz como o rótulo vira a mensagem completa, para
 * o roteador e o especialista saberem o que a pessoa queria depois da escolha.
 */
public final class Choices {

    /** Quantos registros se oferecem quando nenhum bateu com o nome. */
    public static final int MAX_SUGGESTIONS = 10;

    /** Teto do texto que o botão envia: pedido de botão é curto, e o rótulo vem de dado do banco. */
    static final int MAX_REQUEST_LENGTH = 500;

    private Choices() {
    }

    /**
     * Cita um rótulo dentro do pedido do botão: entre aspas, para a vírgula do rótulo ("Talhão 1, fazenda Boa
     * Vista") não passar por separador do pedido. Aspas dentro do rótulo viram apóstrofo. Ponto único do delimitador.
     */
    public static String quote(String text) {
        return "\"" + text.strip().replace('"', '\'') + "\"";
    }

    /**
     * "na fazenda \"Boa Vista\"". Quando o nome já começa com a palavra ("Fazenda Boa Vista"), ela não se repete:
     * {@code na "Fazenda Boa Vista"}.
     *
     * @param phrase preposição e substantivo, como "na fazenda" ou "do talhão"
     */
    public static String ref(String phrase, String label) {
        String noun = phrase.substring(phrase.lastIndexOf(' ') + 1);
        boolean repeats = label.strip().toLowerCase(Locale.ROOT).startsWith(noun.toLowerCase(Locale.ROOT));
        String preposition = phrase.substring(0, Math.max(0, phrase.lastIndexOf(' ')));
        return (repeats ? preposition : phrase) + " " + quote(label);
    }

    /** Acrescenta "prefixo valor" à lista só quando o valor veio: o pedido do botão não carrega campo nulo. */
    public static void addGiven(List<String> given, String prefix, String value) {
        if (!NameRefs.isMissing(value)) {
            given.add(prefix + value.strip());
        }
    }

    /**
     * O pedido inteiro de edição que o botão envia: {@code Editar o talhão "Talhão 1": nome novo X, área 12 ha}.
     * Sem nada a mudar, fica só {@code Editar o talhão "Talhão 1"}.
     *
     * @param phrase artigo e substantivo, como "o talhão"
     */
    public static String editRequest(String phrase, String label, List<String> given) {
        String base = "Editar " + ref(phrase, label);
        return given.isEmpty() ? base : base + ": " + String.join(", ", given);
    }

    /**
     * @param matches  os registros que bateram com o nome (vazio ou mais de um)
     * @param fallback os registros do usuário a oferecer quando nenhum bateu; só é lido nesse caso
     * @param labels   os textos dos botões, na ordem das opções
     * @param request  leva o rótulo de um botão ao pedido inteiro, que o chat envia como mensagem ao clicar
     * @return a resposta ao modelo; sem nenhuma opção a oferecer, a ferramenta termina como recusa
     */
    public static <T> String offer(ToolCallEventBus bus, String requestId, ToolCalls.Call call, String noun,
            String typed, List<T> matches, Supplier<List<T>> fallback, Function<List<T>, List<String>> labels,
            Function<String, String> request) {
        List<T> options = matches.isEmpty() ? fallback.get() : matches;
        if (options.isEmpty()) {
            return call.fail(NameRefs.isMissing(typed) ? "Não encontrei nenhum" + (noun.endsWith("a") ? "a " : " ")
                    + noun + " cadastrad" + (noun.endsWith("a") ? "a." : "o.")
                    : "Não encontrei " + noun + " para '" + typed.strip() + "'. Nada foi gravado.");
        }
        bus.emitChoices(requestId,
                labels.apply(options).stream().map(label -> new Choice(label, normalized(request.apply(label)))).toList());
        return ToolReplies.choicesShown(noun, typed);
    }

    /** Rótulos prontos de um registro que não foi achado: viram botões; sem nenhum, vale o aviso. */
    public static String offerLabels(ToolCallEventBus bus, String requestId, ToolCalls.Call call, String noun,
            String typed, List<String> candidateLabels, String notFoundMessage, Function<String, String> request) {
        if (candidateLabels.isEmpty()) {
            return call.fail(notFoundMessage);
        }
        return offer(bus, requestId, call, noun, typed, candidateLabels, List::of, labels -> labels, request);
    }

    /**
     * Talhão que não foi achado: os rótulos que o resolvedor já separou viram botões; sem nenhum, vale o aviso
     * dele.
     */
    public static String offerFields(ToolCallEventBus bus, String requestId, ToolCalls.Call call, String typed,
            List<String> candidateLabels, String notFoundMessage, Function<String, String> request) {
        if (candidateLabels.isEmpty()) {
            return call.fail(notFoundMessage);
        }
        return offerLabels(bus, requestId, call, "talhão", typed, candidateLabels, notFoundMessage, request);
    }

    /**
     * Vários registros para a pessoa escolher um dentro do pedido que ela já fez ("conclua o plantio do talhão 1"):
     * o quadro de botões, cada um com o registro e o pedido, nessa ordem (o corte do tamanho nunca come o registro).
     * Não aparece com um registro só, sem o pedido da pessoa, ou quando a mensagem já cita um dos registros: é o
     * clique voltando, e o quadro não reaparece em laço.
     *
     * @param token o texto que identifica o registro e o diferencia dos outros (tipo, data e hora, talhão)
     * @return se os botões foram mostrados
     */
    public static <T> boolean offerInRequest(ToolCallEventBus bus, String requestId, String message, List<T> items,
            Function<T, String> label, Function<T, String> token, Function<T, String> detail) {
        if (items.size() < 2 || NameRefs.isMissing(message)) {
            return false;
        }
        String said = NameRefs.fold(message);
        if (items.stream().anyMatch(item -> said.contains(NameRefs.fold(token.apply(item))))) {
            return false;
        }
        String request = message.strip().replaceAll("[.?!]+$", "");
        bus.emitChoices(requestId, items.stream().limit(MAX_SUGGESTIONS)
                .map(item -> new Choice(label.apply(item), normalized(token.apply(item) + ": " + request),
                        detail.apply(item)))
                .toList());
        return true;
    }

    /** Espaços colapsados e tamanho limitado: o valor do botão vira mensagem do chat. */
    public static String normalized(String text) {
        String single = text.replaceAll("\\s+", " ").strip();
        return single.length() <= MAX_REQUEST_LENGTH ? single : single.substring(0, MAX_REQUEST_LENGTH).strip();
    }
}
