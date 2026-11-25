package com.safralogic.backend.modules.agrocalculator.domain.dto;

import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;

/**
 * De onde saiu um cálculo feito a partir do laudo do talhão: o arquivo, quando ele foi lido, a camada usada, a cultura
 * cadastrada no talhão (texto livre) e a região da fazenda. Vai junto do resultado para quem lê saber a base da conta:
 * dois laudos podem ter o mesmo nome de arquivo, e a hora da leitura diz qual deles entrou.
 *
 * @param readAt dia e hora da leitura do laudo ("27/08/2026, 10h09"); nulo quando o laudo não tem data
 */
public record SoilCalculationSource(String reportName, String readAt, String layerName, String crop,
        SoilRegion region) {
}
