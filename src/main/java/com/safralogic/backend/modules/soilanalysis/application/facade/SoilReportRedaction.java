package com.safralogic.backend.modules.soilanalysis.application.facade;

/**
 * Papel de quem manda um laudo em PDF para um modelo de fora do módulo (hoje, o OCR do assistente): o arquivo sai
 * sem CPF, CNPJ, e-mail, telefone e, com o talhão, sem o nome do produtor e da fazenda. É a mesma redação da leitura
 * do laudo pelo módulo, para os dois caminhos não divergirem.
 */
@FunctionalInterface
public interface SoilReportRedaction {

    /**
     * @param pdfBytes o PDF como chegou
     * @param fieldId  o talhão do laudo, se conhecido (traz os nomes cadastrados); nulo procura só os padrões
     * @param userId   o usuário do token, para ler os nomes pelas fachadas com a posse conferida
     * @return o PDF seguro para envio; se sobrar dado pessoal depois da redação, lança PersonalDataLeakException e o
     *         arquivo não deve sair
     */
    byte[] redactForModel(byte[] pdfBytes, Long fieldId, String userId);
}
