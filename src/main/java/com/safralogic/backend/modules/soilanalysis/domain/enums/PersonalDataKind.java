package com.safralogic.backend.modules.soilanalysis.domain.enums;

/** O tipo de dado pessoal achado no laudo antes da leitura pelo modelo; vai para log e métrica no lugar do valor. */
public enum PersonalDataKind {
    CPF,
    CNPJ,
    EMAIL,
    PHONE,
    /** Nome do produtor ou da fazenda que o sistema já tem cadastrado para o talhão do laudo. */
    KNOWN_TERM
}
