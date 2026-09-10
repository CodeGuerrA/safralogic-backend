package com.safralogic.backend.modules.soilanalysis.domain.port;

import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedSoilReport;

/**
 * Saída: lê um PDF de laudo de análise de solo e devolve os valores tipados,
 * como o laudo os imprime. Não converte nada — normalizar é papel de quem usa.
 */
public interface SoilReportExtractionPort {

    ExtractedSoilReport extract(byte[] pdfBytes);
}
