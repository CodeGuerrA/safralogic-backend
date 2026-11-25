package com.safralogic.backend.modules.ai.infrastructure.agent.worker.core;

import java.time.Duration;
import java.util.List;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.port.TaskSnapshotter;
import com.safralogic.backend.modules.ai.application.task.CollectedItem;
import com.safralogic.backend.modules.ai.application.task.SuspendedTask;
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
    private static final Duration TIMEOUT = Duration.ofSeconds(6);

    private final ChatClient taskSnapshotAgent;
    private final ChatMemoryRepository memory;

    public TaskSnapshotWorker(@Qualifier("taskSnapshotAgent") ChatClient taskSnapshotAgent,
            ChatMemoryRepository memory) {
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
        List<Message> messages = memory.findByConversationId(userId);
        if (messages.isEmpty()) {
            return null;
        }
        List<Message> recent = messages.subList(Math.max(0, messages.size() - LAST_MESSAGES), messages.size());
        String conversation = "<conversation>\n" + asText(recent) + "</conversation>";
        TaskSnapshot snapshot = taskSnapshotAgent.prompt().user(conversation).call().entity(TaskSnapshot.class);
        if (snapshot == null || !snapshot.pending()) {
            return null;
        }
        try {
            return new SuspendedTask(flow, route, snapshot.title(), cleanCollected(snapshot.collected()),
                    cleanMissing(snapshot.missing()));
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

    private static List<String> cleanMissing(List<String> missing) {
        if (missing == null) {
            return null;
        }
        return missing.stream().filter(item -> !isBlank(item)).toList();
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }

    private static String asText(List<Message> messages) {
        StringBuilder text = new StringBuilder();
        for (Message message : messages) {
            MessageType type = message.getMessageType();
            if (type == MessageType.USER || type == MessageType.ASSISTANT) {
                String speaker = type == MessageType.USER ? "Pessoa" : "Assistente";
                text.append(speaker).append(": ").append(message.getText()).append('\n');
            }
        }
        return text.toString();
    }
}
