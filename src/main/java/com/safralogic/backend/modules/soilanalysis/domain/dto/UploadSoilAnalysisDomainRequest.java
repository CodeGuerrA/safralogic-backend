package com.safralogic.backend.modules.soilanalysis.domain.dto;

import java.util.Arrays;
import java.util.Objects;

public record UploadSoilAnalysisDomainRequest(
        Long fieldId,
        String fileName,
        byte[] content,
        String contentType,
        long fileSizeBytes
) {

    // Records comparam arrays por referência — override necessário para comparar por conteúdo (SonarQube S6218)
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof UploadSoilAnalysisDomainRequest(
                Long otherFieldId,
                String otherFileName,
                byte[] otherContent,
                String otherContentType,
                long otherFileSizeBytes
        ))) return false;
        return otherFileSizeBytes == fileSizeBytes
                && Objects.equals(fieldId, otherFieldId)
                && Objects.equals(fileName, otherFileName)
                && Arrays.equals(content, otherContent)
                && Objects.equals(contentType, otherContentType);
    }

    @Override
    public int hashCode() {
        int result = Objects.hash(fieldId, fileName, contentType, fileSizeBytes);
        result = 31 * result + Arrays.hashCode(content);
        return result;
    }

    @Override
    public String toString() {
        return "UploadSoilAnalysisDomainRequest["
                + "fieldId=" + fieldId
                + ", fileName=" + fileName
                + ", content=" + Arrays.toString(content)
                + ", contentType=" + contentType
                + ", fileSizeBytes=" + fileSizeBytes
                + ']';
    }
}
