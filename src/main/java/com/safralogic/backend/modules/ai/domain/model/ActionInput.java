package com.safralogic.backend.modules.ai.domain.model;

/**
 * O que a pessoa digitou no cartão de Confirmar. Chega pelo corpo do confirmar e vai só ao comando: nunca ao modelo,
 * ao log nem à memória da conversa.
 *
 * @param document o CPF ou CNPJ digitado, ou nulo
 */
public record ActionInput(String document) {

    /** O clique sem nada digitado (o confirmar sem corpo). */
    public static final ActionInput NONE = new ActionInput(null);

    /** Sem o número: o toString padrão do record levaria o documento a qualquer log que imprimisse o objeto. */
    @Override
    public String toString() {
        return "ActionInput[document=" + (document == null ? "ausente" : "informado") + "]";
    }
}
