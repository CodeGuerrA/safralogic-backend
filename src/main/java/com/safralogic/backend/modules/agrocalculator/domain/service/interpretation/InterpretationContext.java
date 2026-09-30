package com.safralogic.backend.modules.agrocalculator.domain.service.interpretation;

import java.math.BigDecimal;

/**
 * O que a escolha da tabela precisa além do teor: se a camada é de subsolo (começa em 20 cm
 * ou mais), a CTC a pH 7 (nula quando falta teor para calculá-la) e a cultura do talhão.
 */
public record InterpretationContext(boolean subsoil, BigDecimal totalCec, String crop) {
}
