package com.safralogic.backend.modules.ai.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.safralogic.backend.modules.ai.domain.enums.ActionType;
import com.safralogic.backend.modules.ai.domain.enums.PendingActionKind;

/**
 * Ação que o assistente propôs e que só vale quando o dono clica em Confirmar (ou, no caso do desfazer,
 * em Desfazer). Nada é gravado enquanto ela está aqui.
 *
 * @param conversationId a conversa na memória do especialista que propôs; é onde o cancelamento deixa a nota
 * @param summaryLines o que vai mudar, linha a linha; montado com dados lidos do sistema, nunca do texto do modelo
 * @param link         caminho da tela do registro, ou nulo
 * @param command      o que gravar quando confirmada
 */
public record PendingAction(
        UUID id,
        String ownerId,
        String conversationId,
        ActionType type,
        PendingActionKind kind,
        List<String> summaryLines,
        String link,
        Instant createdAt,
        Instant expiresAt,
        ActionCommand command) {

    /** Quanto tempo a ação espera o clique; fonte única para o serviço e para o armazenamento. */
    public static final Duration VALIDITY = Duration.ofMinutes(10);

    public PendingAction {
        summaryLines = List.copyOf(summaryLines);
    }

    /** A proposta na conversa da própria pessoa, a que os especialistas de ferramentas dividem. */
    public static PendingAction proposal(String ownerId, ActionType type, List<String> summaryLines, String link,
            ActionCommand command, Instant now, Duration validity) {
        return proposal(ownerId, ownerId, type, summaryLines, link, command, now, validity);
    }

    public static PendingAction proposal(String ownerId, String conversationId, ActionType type,
            List<String> summaryLines, String link, ActionCommand command, Instant now, Duration validity) {
        return create(ownerId, conversationId, type, PendingActionKind.PROPOSAL, summaryLines, link, command, now,
                validity);
    }

    public static PendingAction undoOf(String ownerId, String conversationId, ActionType type, UndoPlan plan,
            String link, Instant now, Duration validity) {
        return create(ownerId, conversationId, type, PendingActionKind.UNDO, plan.summaryLines(), link,
                plan.command(), now, validity);
    }

    public boolean isExpiredAt(Instant now) {
        return !expiresAt.isAfter(now);
    }

    private static PendingAction create(String ownerId, String conversationId, ActionType type,
            PendingActionKind kind, List<String> summaryLines, String link, ActionCommand command, Instant now,
            Duration validity) {
        return new PendingAction(UUID.randomUUID(), ownerId, conversationId, type, kind, summaryLines, link, now,
                now.plus(validity), command);
    }
}
