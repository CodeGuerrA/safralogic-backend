package com.safralogic.backend.modules.soilanalysis.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.soilanalysis.domain.enums.SoilAnalysisErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

@Getter
public class SoilAnalysisNotFoundException extends BusinessException {

    private final Long soilAnalysisId;

    public SoilAnalysisNotFoundException(Long id) {
        super(SoilAnalysisErrorCode.SOIL_ANALYSIS_NOT_FOUND.getMessageKey(),
                "Análise de solo não encontrada: id=" + id,
                HttpStatus.NOT_FOUND);
        this.soilAnalysisId = id;
        if (id != null) {
            addMetadata("soilAnalysisId", id);
        }
    }
}
