package com.safralogic.backend.modules.ai.infrastructure.agent.worker.core;

import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.port.ConversationLine;
import com.safralogic.backend.modules.ai.application.port.ConversationLine.Speaker;
import com.safralogic.backend.modules.ai.application.port.ConversationHistory;
import com.safralogic.backend.modules.ai.application.port.TaskSnapshotter;
import com.safralogic.backend.modules.ai.application.task.CollectedItem;
import com.safralogic.backend.modules.ai.application.task.SuspendedTask;
import com.safralogic.backend.modules.ai.application.task.TaskText;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * Tira o retrato da coleta aberta: o modelo lê o fim da conversa e diz o que já foi informado e o que falta.
 * Qualquer falha ou resposta sem o que retomar vira vazio; a conversa nunca é logada (pode ter CPF/CNPJ).
 */
@Slf4j
@Component
public class TaskSnapshotWorker implements TaskSnapshotter {

    private static final int LAST_MESSAGES = 12;
    /** Rótulo (na forma de {@link TaskText#key}) do campo de data, e as partes dela que ele já cobre. */
    private static final String DATE_LABEL = "data";
    private static final Set<String> DATE_PARTS = Set.of("dia", "mes", "ano");
    private static final Duration TIMEOUT = Duration.ofSeconds(6);

    private final ChatClient taskSnapshotAgent;
    private final ConversationHistory memory;

    public TaskSnapshotWorker(@Qualifier("taskSnapshotAgent") ChatClient taskSnapshotAgent,
            ConversationHistory memory) {
        this.taskSnapshotAgent = taskSnapshotAgent;
        this.memory = memory;
    }

    /** O que o modelo devolve; a validação de verdade é a do {@link SuspendedTask}. */
    public record TaskSnapshot(boolean pending, String title, List<CollectedItem> collected, List<String> missing) {
    }

    @Override
    public Mono<SuspendedTask> snapshot(String userId, FlowState flow, RouteDecision route) {
        return Mono.fromCallable(() -> takeSnapshot(userId, flow, route))
                .subscribeOn(Schedulers.boundedElastic())
                .timeout(TIMEOUT)
                .onErrorResume(e -> {
                    log.warn("AI task snapshot failed: {}", e.getClass().getSimpleName());
                    return Mono.empty();
                });
    }

    /** Devolve null (vira Mono vazio) quando não há o que guardar. */
    private SuspendedTask takeSnapshot(String userId, FlowState flow, RouteDecision route) {
        List<ConversationLine> recent = memory.recentMessages(userId, LAST_MESSAGES);
        if (recent.isEmpty()) {
            return null;
        }
        String conversation = "<conversation>\n" + asText(recent) + "</conversation>";
        TaskSnapshot snapshot = taskSnapshotAgent.prompt().user(conversation).call().entity(TaskSnapshot.class);
        if (snapshot == null || !snapshot.pending()) {
            return null;
        }
        try {
            List<CollectedItem> collected = cleanCollected(snapshot.collected());
            return new SuspendedTask(flow, route, snapshot.title(), collected,
                    cleanMissing(snapshot.missing(), collected));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** O modelo às vezes devolve itens vazios; tira antes de montar a tarefa (null segue para a validação dela). */
    private static List<CollectedItem> cleanCollected(List<CollectedItem> collected) {
        if (collected == null) {
            return null;
        }
        return collected.stream()
                .filter(item -> item != null && !isBlank(item.label()) && !isBlank(item.value()))
                .toList();
    }

    /**
     * Tira do que falta o vazio e o que já foi informado: o modelo às vezes repete um campo do "Já informado", ou
     * pede parte dele ("Falta: Mês" com a data 09/12 informada, 07/12). Se nada sobra, não há o que retomar.
     */
    private static List<String> cleanMissing(List<String> missing, List<CollectedItem> collected) {
        if (missing == null) {
            return null;
        }
        Set<String> informed = collected == null ? Set.of()
                : collected.stream().map(item -> TaskText.key(item.label())).collect(Collectors.toSet());
        boolean dateInformed = informed.stream().anyMatch(label -> label.contains(DATE_LABEL));
        return missing.stream()
                .filter(item -> !isBlank(item))
                .filter(item -> !informed.contains(TaskText.key(item)))
                .filter(item -> !(dateInformed && DATE_PARTS.contains(TaskText.key(item))))
                .toList();
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }

    private static String asText(List<ConversationLine> lines) {
        StringBuilder text = new StringBuilder();
        for (ConversationLine line : lines) {
            String speaker = line.speaker() == Speaker.PERSON ? "Pessoa" : "Assistente";
            text.append(speaker).append(": ").append(line.text()).append('\n');
        }
        return text.toString();
    }
}
