package com.safralogic.backend.modules.soilanalysis.domain.port;

import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedSoilReport;
import com.safralogic.backend.modules.soilanalysis.domain.model.PersonalDataTerms;

/**
 * Saída: lê um PDF de laudo de análise de solo e devolve os valores tipados,
 * como o laudo os imprime. Não converte nada — normalizar é papel de quem usa.
 *
 * O laudo sai do sistema para o modelo: quem implementa tira dele os dados pessoais
 * ({@link SoilReportRedactionPort}) antes de qualquer envio, com os nomes conhecidos dados aqui.
 */
public interface SoilReportExtractionPort {

    ExtractedSoilReport extract(byte[] pdfBytes, PersonalDataTerms knownTerms);
}
