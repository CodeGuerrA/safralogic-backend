package com.safralogic.backend.modules.soilanalysis.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum SoilAnalysisErrorCode {

    SOIL_ANALYSIS_NOT_FOUND("soil-analysis.not-found"),
    SOIL_ANALYSIS_INVALID_FILE_TYPE("soil-analysis.invalid-file-type"),
    SOIL_ANALYSIS_FILE_TOO_LARGE("soil-analysis.file-too-large"),
    SOIL_ANALYSIS_UPLOAD_FAILED("soil-analysis.upload-failed"),
    SOIL_ANALYSIS_READ_FAILED("soil-analysis.read-failed"),
    SOIL_ANALYSIS_DELETE_FAILED("soil-analysis.delete-failed"),
    SOIL_ANALYSIS_LAYER_NOT_FOUND("soil-analysis.layer-not-found"),
    SOIL_ANALYSIS_ALREADY_REVIEWED("soil-analysis.already-reviewed"),
    SOIL_ANALYSIS_EXTRACTION_IN_PROGRESS("soil-analysis.extraction-in-progress"),
    SOIL_ANALYSIS_INVALID_REVIEW_VALUE("soil-analysis.invalid-review-value"),
    SOIL_ANALYSIS_INVALID_SAMPLE_LINK("soil-analysis.invalid-sample-link");

    private final String messageKey;
}
