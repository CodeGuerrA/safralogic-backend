package com.safralogic.backend.modules.soilanalysis.domain.util;

/** O teto do laudo em PDF, numa fonte única para o upload e para o anexo do chat. */
public final class SoilAnalysisPdfLimits {

    /** 15 MB decodificados. */
    public static final long MAX_BYTES = 15L * 1024 * 1024;

    private SoilAnalysisPdfLimits() {
    }
}
