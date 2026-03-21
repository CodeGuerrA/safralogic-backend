package com.safralogic.backend.modules.soilanalysis.domain.dto;

public record UploadSoilAnalysisDomainRequest(
        Long fieldId,
        String fileName,
        byte[] content,
        String contentType,
        long fileSizeBytes
) {}
