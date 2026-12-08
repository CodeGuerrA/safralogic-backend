package com.safralogic.backend.modules.soilanalysis.domain.port;

import com.safralogic.backend.modules.soilanalysis.domain.exception.PersonalDataLeakException;
import com.safralogic.backend.modules.soilanalysis.domain.model.PersonalDataTerms;
import com.safralogic.backend.modules.soilanalysis.domain.model.RedactedSoilReport;

/**
 * Saída: tira do laudo os dados pessoais antes de ele sair do sistema para o modelo (LGPD, Lei 13.709/2018, art. 6º,
 * III, princípio da necessidade; https://normas.leg.br/?urn=urn:lex:br:federal:lei:2018-08-14;13709, texto conferido
 * em 07/12/2026). Cobrir com uma caixa preta não basta, o texto continua no arquivo: a página com achado deixa de ter
 * texto e vira imagem com o achado coberto; a página sem achado fica como está. Os metadados do documento saem.
 */
public interface SoilReportRedactionPort {

    /**
     * @param pdfBytes o laudo como chegou (normalizar é parte do contrato: o resultado é um PDF regravado)
     * @param terms    nomes conhecidos do talhão; {@link PersonalDataTerms#none()} procura só CPF, CNPJ, e-mail e
     *                 telefone
     * @return o laudo seguro para envio e o resumo do que foi feito
     * @throws PersonalDataLeakException se a conferência do arquivo final ainda achar dado pessoal
     * @throws IllegalArgumentException  se o arquivo não for um PDF legível
     */
    RedactedSoilReport redact(byte[] pdfBytes, PersonalDataTerms terms);
}
