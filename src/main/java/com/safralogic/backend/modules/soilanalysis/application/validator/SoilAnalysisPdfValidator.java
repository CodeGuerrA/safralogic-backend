package com.safralogic.backend.modules.soilanalysis.application.validator;

import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisBusinessException;
import com.safralogic.backend.modules.soilanalysis.domain.enums.SoilAnalysisErrorCode;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class SoilAnalysisPdfValidator {

    private static final String PDF_CONTENT_TYPE = "application/pdf";

    public void validate(MultipartFile file) {
        String contentType = file.getContentType();
        if (!PDF_CONTENT_TYPE.equals(contentType)) {
            log.warn("Tipo de arquivo inválido: contentType={}", contentType);
            throw new SoilAnalysisBusinessException(SoilAnalysisErrorCode.SOIL_ANALYSIS_INVALID_FILE_TYPE,
                    "Tipo de arquivo inválido: " + contentType + ". Apenas PDF é aceito.");
        }
    }
}
