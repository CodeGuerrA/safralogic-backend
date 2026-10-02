package com.safralogic.backend.modules.soilanalysis.domain.dto;

import java.util.List;

/**
 * O laudo inteiro, como o modelo leu. columnHeaders são os cabeçalhos das colunas que o modelo
 * diz ter enxergado, na ordem, antes de ler os valores (EXT-06); promptVersion não vem do
 * modelo: o adapter preenche com a versão do prompt usada.
 */
public record ExtractedSoilReport(
        String labName,
        String reportDate,
        String protocol,
        List<ExtractedLayer> layers,
        List<String> columnHeaders,
        String promptVersion) {

    /** A mesma leitura, carimbada com a versão do prompt que a produziu. */
    public ExtractedSoilReport withPromptVersion(String version) {
        return new ExtractedSoilReport(labName, reportDate, protocol, layers, columnHeaders, version);
    }
}
