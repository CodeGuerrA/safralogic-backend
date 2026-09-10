package com.safralogic.backend.modules.soilanalysis.domain.enums;

/** Estado da leitura automática do laudo. */
public enum ExtractionStatus {
    /** Laudo recebido, extração ainda não concluída. */
    PENDING,
    /** Valores lidos e gravados. */
    EXTRACTED,
    /** A leitura falhou; a interface oferece reprocessar. */
    FAILED,
    /** Um agrônomo revisou e ajustou os valores lidos. */
    REVIEWED
}
