package com.safralogic.backend.modules.ai.infrastructure.event;

/**
 * Uma opção que o chat mostra como botão quando o nome digitado não bate com um registro só.
 *
 * @param label o que a pessoa lê no botão
 * @param value o texto que o chat envia como mensagem quando ela clica
 */
public record Choice(String label, String value) {
}
