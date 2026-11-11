package com.safralogic.backend.shared.exception;

import lombok.Getter;

/**
 * Recusa de uma regra do domínio: a entidade, o valor ou a calculadora não aceitou o que recebeu.
 * Não conhece HTTP nem framework, para o domínio poder lançá-la. Carrega a chave da mensagem
 * ({@code messages.properties}); a borda decide a resposta: 400 na API, e a mensagem repassada no chat.
 * Erro que pede outro status continua sendo {@link BusinessException}, lançada da aplicação para fora.
 */
@Getter
public abstract class DomainRuleException extends RuntimeException {

    private final String messageKey;

    protected DomainRuleException(String messageKey, String message) {
        super(message);
        this.messageKey = messageKey;
    }
}
