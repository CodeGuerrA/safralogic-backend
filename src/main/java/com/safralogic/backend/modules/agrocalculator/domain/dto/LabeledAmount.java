package com.safralogic.backend.modules.agrocalculator.domain.dto;

import java.math.BigDecimal;

/** Um número que entrou ou saiu de um cálculo, com o nome e a unidade como o agrônomo os lê. */
public record LabeledAmount(String label, BigDecimal value, String unit) {
}
