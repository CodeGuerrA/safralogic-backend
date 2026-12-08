package com.safralogic.backend.modules.soilanalysis.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.soilanalysis.application.facade.SoilReportRedaction;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilReportRedactionPort;

import lombok.RequiredArgsConstructor;

/** A redação do laudo para quem está fora do módulo: os nomes do talhão, se houver, e a porta de redação. */
@Service
@RequiredArgsConstructor
public class SoilReportRedactionService implements SoilReportRedaction {

    private final SoilReportPersonalTermsLoader termsLoader;
    private final SoilReportRedactionPort redactionPort;

    @Override
    public byte[] redactForModel(byte[] pdfBytes, Long fieldId, String userId) {
        return redactionPort.redact(pdfBytes, termsLoader.load(fieldId, userId)).pdf();
    }
}
