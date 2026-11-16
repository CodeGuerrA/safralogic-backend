package com.safralogic.backend.modules.ai.domain.model;

/**
 * O que a gravação devolve.
 *
 * @param message frase para a pessoa, em português
 * @param link    caminho da tela do registro, ou nulo
 * @param undo    como voltar ao estado anterior, ou nulo quando não há volta (criação)
 */
public record ActionResult(String message, String link, UndoPlan undo) {

    public static ActionResult saved(String message, String link) {
        return new ActionResult(message, link, null);
    }

    public static ActionResult savedWithUndo(String message, String link, UndoPlan undo) {
        return new ActionResult(message, link, undo);
    }
}
