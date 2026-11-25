package com.safralogic.backend.modules.ai.infrastructure.agent.tools.agronomy;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;

import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilChoiceToken;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilSelection;
import com.safralogic.backend.modules.ai.application.service.ChatRetention;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.NameRefs;

/**
 * O laudo, a camada e o número do método que valem numa conta do solo. Quem preenche esses argumentos é o modelo, e ele
 * pode copiar a escolha de um cálculo anterior da conversa: a conta sairia sem a pessoa escolher, de um laudo que ela
 * não viu. A escolha só vale quando está na mensagem atual (o que a pessoa digitou ou o pedido que o botão mandou) ou
 * quando já foi feita nesta mesma conta, que espera a próxima resposta. Terminada a conta, nada fica.
 */
@Component
public class SoilChoiceGuard {

    /** A conta parada numa pergunta, por pessoa: o talhão e o que já se escolheu. */
    private record InProgress(long fieldId, SoilSelection chosen) {
    }

    /** Some com a conversa: escolha abandonada não fica guardada para sempre, e o total tem teto. */
    private final Cache<String, InProgress> inProgress;

    public SoilChoiceGuard() {
        this(Ticker.systemTicker());
    }

    /** Construtor de teste: o relógio entra por fora para o teste avançar o tempo. */
    SoilChoiceGuard(Ticker ticker) {
        this.inProgress = Caffeine.newBuilder()
                .expireAfterWrite(ChatRetention.IDLE)
                .maximumSize(ChatRetention.MAX_CONVERSATIONS)
                .ticker(ticker)
                .build();
    }

    /** Só o que a pessoa escolheu para esta conta; o resto volta vazio, e a calculadora pergunta. */
    public SoilSelection admit(String userId, long fieldId, String message, SoilSelection asked) {
        InProgress current = inProgress.getIfPresent(userId);
        SoilSelection pending = current != null && current.fieldId() == fieldId ? current.chosen() : SoilSelection.NONE;
        return new SoilSelection(admit(asked.report(), pending.report(), message),
                admit(asked.layer(), pending.layer(), message), admit(asked.method(), pending.method(), message));
    }

    /** A conta parou numa pergunta: o que já se escolheu vale para a resposta seguinte, no mesmo talhão. */
    public void waitForNextChoice(String userId, long fieldId, SoilSelection chosen) {
        inProgress.put(userId, new InProgress(fieldId, chosen));
    }

    /** A conta saiu, ou parou sem pergunta: o próximo pedido começa do laudo. */
    public void finish(String userId) {
        inProgress.invalidate(userId);
    }

    private static String admit(String value, String pending, String message) {
        if (NameRefs.isMissing(value)) {
            return null;
        }
        if (!NameRefs.isMissing(pending) && SoilChoiceToken.sameTitle(value, pending)) {
            return value;
        }
        if (NameRefs.isMissing(message)) {
            return null;
        }
        // Número só vale como a resposta inteira: o "1" de "Talhão 1" não é a escolha do 1º laudo.
        var number = SoilChoiceToken.parseNumber(value);
        if (number.isPresent()) {
            return number.equals(SoilChoiceToken.parseNumber(message)) ? value : null;
        }
        return words(message).containsAll(words(value)) ? value : null;
    }

    private static Set<String> words(String text) {
        return Arrays.stream(SoilChoiceToken.normalize(text).split("[^\\p{L}\\p{N}º]+"))
                .filter(word -> !word.isEmpty())
                .collect(Collectors.toSet());
    }
}
