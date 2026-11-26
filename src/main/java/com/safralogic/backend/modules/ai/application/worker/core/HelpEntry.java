package com.safralogic.backend.modules.ai.application.worker.core;

import java.util.List;

/**
 * Um bloco da apresentação do assistente ("o que você faz?"), declarado pelo especialista junto do próprio
 * {@link RouteGuide}: a mesma fonte serve ao roteador e à ajuda, então ferramenta nova entra na apresentação sem
 * editar o texto do assistente geral.
 *
 * @param block   o nome do bloco como a pessoa lê (ex.: "Alertas")
 * @param does    a frase do que o assistente faz nesse bloco
 * @param example um pedido de exemplo, sem aspas (a apresentação as coloca)
 * @param tools   as ferramentas do chat que o bloco cobre, como {@code Classe.método}; um teste reprova
 *                ferramenta do chat que nenhum bloco cita
 */
public record HelpEntry(String block, String does, String example, List<String> tools) {

    private static final String TABLE_SEPARATOR = "|";

    public HelpEntry {
        block = requireText(block, "bloco");
        does = requireText(does, "o que faz");
        example = requireText(example, "exemplo");
        if (tools == null || tools.isEmpty()) {
            throw new IllegalArgumentException("A entrada de ajuda '" + block + "' precisa citar ao menos uma ferramenta");
        }
        tools = List.copyOf(tools);
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("A entrada de ajuda precisa do campo " + field);
        }
        if (value.contains(TABLE_SEPARATOR)) {
            throw new IllegalArgumentException("O campo " + field + " da ajuda não pode ter '|': quebra a tabela");
        }
        return value;
    }
}
