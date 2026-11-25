package com.safralogic.backend.modules.ai.infrastructure.agent.event;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Uma opção que o chat mostra como botão quando o nome digitado não bate com um registro só. O chat desenha o número
 * ao lado, o rótulo em negrito e o detalhe embaixo: nada disso vai dentro do rótulo.
 *
 * @param label  o título que a pessoa lê no botão, sem número
 * @param value  o texto que o chat envia como mensagem quando ela clica
 * @param detail o que desempata ou explica a opção (a data da leitura, a situação); {@code null} quando não há, e
 *               então o campo nem vai no evento
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Choice(String label, String value, String detail) {

    public Choice(String label, String value) {
        this(label, value, null);
    }
}
