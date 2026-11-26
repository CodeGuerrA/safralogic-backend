package com.safralogic.backend.modules.ai.application.worker.core;

import java.util.List;
import java.util.Objects;

import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

/**
 * O que uma rota conta ao classificador: o trecho dela na lista de categorias e os pontos em que o prompt do
 * roteador cita rotas pelo nome. Cada especialista traz o próprio guia, e o roteador monta o prompt com todos,
 * na ordem do {@link RouteDecision} (que também diz o fluxo que a rota abre); por isso um especialista novo entra sem editar o texto do roteador.
 *
 * @param route          a rota descrita
 * @param text           o trecho da lista de categorias, começando por "- NOME: ..."; as linhas seguintes (as
 *                       fronteiras da rota) vêm recuadas em dois espaços
 * @param keepsFlow      se uma resposta curta no meio do fluxo continua nesta rota; falso para a rota geral
 * @param switchExamples exemplos de troca de fluxo ("Current Flow X + "frase" -> ROTA"), sem pontuação final
 * @param help           os blocos que a rota ganha na apresentação do assistente ("o que você faz?"), na ordem em
 *                       que aparecem; vazio para a rota que não se apresenta (a retomada)
 */
public record RouteGuide(RouteDecision route, String text, boolean keepsFlow, List<String> switchExamples,
        List<HelpEntry> help) {

    /** O guia só do roteador, sem apresentação. */
    public RouteGuide(RouteDecision route, String text, boolean keepsFlow, List<String> switchExamples) {
        this(route, text, keepsFlow, switchExamples, List.of());
    }

    public RouteGuide {
        Objects.requireNonNull(route, "A rota é obrigatória");
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("O guia da rota " + route + " precisa de texto");
        }
        switchExamples = switchExamples == null ? List.of() : List.copyOf(switchExamples);
        help = help == null ? List.of() : List.copyOf(help);
    }
}
