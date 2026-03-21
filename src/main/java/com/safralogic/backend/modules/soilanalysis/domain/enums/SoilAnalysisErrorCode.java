package com.safralogic.backend.modules.soilanalysis.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum SoilAnalysisErrorCode {

    SOIL_ANALYSIS_NOT_FOUND("soil-analysis.not-found"),
    SOIL_ANALYSIS_INVALID_FILE_TYPE("soil-analysis.invalid-file-type"),
    SOIL_ANALYSIS_UPLOAD_FAILED("soil-analysis.upload-failed"),
    SOIL_ANALYSIS_READ_FAILED("soil-analysis.read-failed"),
    SOIL_ANALYSIS_DELETE_FAILED("soil-analysis.delete-failed");

    private final String messageKey;
}
