package com.safralogic.backend.modules.ai.application.exception;

import java.util.regex.Pattern;

import com.safralogic.backend.shared.exception.BusinessException;
import com.safralogic.backend.shared.exception.DomainRuleException;

import lombok.extern.slf4j.Slf4j;

/**
 * Texto de erro que vai para quem conversa com o assistente. Erro de negócio e recusa do domínio trazem
 * mensagem escrita para o usuário e passam adiante; qualquer outro (banco, rede, API do modelo) pode carregar SQL,
 * URL ou trecho de resposta de terceiros, então vira frase fixa e o detalhe fica só no log.
 */
@Slf4j
public final class UserFacingError {

    /** O sufixo técnico que as exceções de negócio põem na mensagem: ": id=42", ", cycleId=7", " (fieldId=3)". */
    private static final Pattern TECHNICAL_ID = Pattern
            .compile("[\\s,;:(]*\\b(?:[a-z]+Id|[a-z]+_id|id)\\s*=\\s*[^\\s,;)]+\\)?");

    private UserFacingError() {
    }

    /** {@code action} é a frase do que falhou, ex.: "Erro ao agendar operação". */
    public static String of(String action, Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause() == cause ? null : cause.getCause()) {
            if (cause instanceof BusinessException || cause instanceof DomainRuleException) {
                return action + ": " + withoutInternalIds(cause.getMessage());
            }
        }
        log.error("{}: {}", action, error.toString(), error);
        return action + ". Tente novamente em instantes.";
    }

    /** Identificador interno não ajuda quem conversa e expõe a chave do registro: sai da frase. */
    static String withoutInternalIds(String message) {
        return message == null ? "" : TECHNICAL_ID.matcher(message).replaceAll("").strip();
    }
}
