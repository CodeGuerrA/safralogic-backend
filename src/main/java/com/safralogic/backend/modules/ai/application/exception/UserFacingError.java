package com.safralogic.backend.modules.ai.application.exception;

import com.safralogic.backend.shared.exception.BusinessException;

import lombok.extern.slf4j.Slf4j;

/**
 * Texto de erro que vai para quem conversa com o assistente. Erro de negócio traz mensagem escrita
 * para o usuário e passa adiante; qualquer outro (banco, rede, API do modelo) pode carregar SQL,
 * URL ou trecho de resposta de terceiros, então vira frase fixa e o detalhe fica só no log.
 */
@Slf4j
public final class UserFacingError {

    private UserFacingError() {
    }

    /** {@code action} é a frase do que falhou, ex.: "Erro ao agendar operação". */
    public static String of(String action, Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause() == cause ? null : cause.getCause()) {
            if (cause instanceof BusinessException) {
                return action + ": " + cause.getMessage();
            }
        }
        log.error("{}: {}", action, error.toString(), error);
        return action + ". Tente novamente em instantes.";
    }
}
