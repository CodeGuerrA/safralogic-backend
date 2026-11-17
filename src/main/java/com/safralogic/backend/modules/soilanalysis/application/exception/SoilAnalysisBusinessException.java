package com.safralogic.backend.modules.soilanalysis.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.soilanalysis.domain.enums.SoilAnalysisErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

@Getter
public class SoilAnalysisBusinessException extends BusinessException {

    private final SoilAnalysisErrorCode soilAnalysisErrorCode;

    private static HttpStatus resolveStatus(SoilAnalysisErrorCode code) {
        return switch (code) {
            case SOIL_ANALYSIS_INVALID_FILE_TYPE, SOIL_ANALYSIS_INVALID_REVIEW_VALUE,
                    SOIL_ANALYSIS_INVALID_SAMPLE_LINK -> HttpStatus.BAD_REQUEST;
            case SOIL_ANALYSIS_FILE_TOO_LARGE -> HttpStatus.PAYLOAD_TOO_LARGE;
            case SOIL_ANALYSIS_NOT_FOUND, SOIL_ANALYSIS_LAYER_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case SOIL_ANALYSIS_ALREADY_REVIEWED, SOIL_ANALYSIS_EXTRACTION_IN_PROGRESS -> HttpStatus.CONFLICT;
            case SOIL_ANALYSIS_UPLOAD_FAILED, SOIL_ANALYSIS_READ_FAILED,
                    SOIL_ANALYSIS_DELETE_FAILED -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
    }

    public SoilAnalysisBusinessException(SoilAnalysisErrorCode code, String message) {
        super(code.getMessageKey(), message, resolveStatus(code));
        this.soilAnalysisErrorCode = code;
    }

    public SoilAnalysisBusinessException(SoilAnalysisErrorCode code, String message, Throwable cause) {
        super(code.getMessageKey(), message, cause, resolveStatus(code));
        this.soilAnalysisErrorCode = code;
    }

    /** Código estável para a tela decidir sem ler o texto: só os dois conflitos do reprocessamento o expõem. */
    @Override
    public String getPublicCode() {
        return switch (soilAnalysisErrorCode) {
            case SOIL_ANALYSIS_ALREADY_REVIEWED, SOIL_ANALYSIS_EXTRACTION_IN_PROGRESS -> soilAnalysisErrorCode.name();
            default -> null;
        };
    }
}
