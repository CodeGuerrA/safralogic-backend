package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationUnit;

/**
 * O teor como o laudo o imprime. Quando a tabela usa a mesma unidade, é ele que se compara:
 * 15 mg/dm³ guardado como 0,0384 cmolc volta como 15,01 mg e mudaria a classe.
 */
public record PrintedContent(BigDecimal value, InterpretationUnit unit) {
}
