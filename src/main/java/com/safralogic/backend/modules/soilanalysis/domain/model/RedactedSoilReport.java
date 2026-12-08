package com.safralogic.backend.modules.soilanalysis.domain.model;

import java.util.List;
import java.util.Map;

import com.safralogic.backend.modules.soilanalysis.domain.enums.PersonalDataKind;

/**
 * O laudo pronto para ir ao modelo e o que a redação fez nele, sem nenhum dado pessoal: só páginas e contagens.
 *
 * @param pdf              o PDF sem os dados achados e sem metadados
 * @param pageCount        páginas do arquivo
 * @param redactedPages    páginas (a partir de 1) trocadas por imagem com os achados cobertos
 * @param pagesWithoutText páginas (a partir de 1) sem camada de texto, como o laudo escaneado: sem texto não há
 *                         posição para achar o dado, e a página vai como está
 * @param findingsByKind   quantos achados de cada tipo
 */
public record RedactedSoilReport(byte[] pdf, int pageCount, List<Integer> redactedPages,
        List<Integer> pagesWithoutText, Map<PersonalDataKind, Integer> findingsByKind) {

    public RedactedSoilReport {
        redactedPages = List.copyOf(redactedPages);
        pagesWithoutText = List.copyOf(pagesWithoutText);
        findingsByKind = Map.copyOf(findingsByKind);
    }
}
