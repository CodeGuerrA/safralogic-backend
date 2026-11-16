package com.safralogic.backend.modules.ai.domain.model;

import java.util.List;

/**
 * A ação inversa de uma edição ou remarcação, montada com o estado lido ANTES de gravar.
 *
 * @param summaryLines o que o desfazer devolve, linha a linha, em português
 * @param command      grava o estado anterior
 */
public record UndoPlan(List<String> summaryLines, ActionCommand command) {
}
