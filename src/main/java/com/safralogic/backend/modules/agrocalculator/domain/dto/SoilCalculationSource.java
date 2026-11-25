package com.safralogic.backend.modules.agrocalculator.domain.dto;

import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;

/**
 * De onde saiu um cálculo feito a partir do laudo do talhão: o arquivo, a camada usada, a cultura cadastrada no
 * talhão (texto livre) e a região da fazenda. Vai junto do resultado para quem lê saber a base da conta.
 */
public record SoilCalculationSource(String reportName, String layerName, String crop, SoilRegion region) {
}
