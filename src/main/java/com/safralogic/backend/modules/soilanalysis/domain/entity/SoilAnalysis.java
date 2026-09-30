package com.safralogic.backend.modules.soilanalysis.domain.entity;

import java.time.LocalDateTime;

import com.safralogic.backend.modules.soilanalysis.domain.enums.ExtractionStatus;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class SoilAnalysis {

    private Long id;
    private Long fieldId;
    private Long cycleId;
    private String fileName;
    private String objectKey;
    private ExtractionStatus extractionStatus;
    private LocalDateTime extractedAt;
    private String extractionModel;
    /** Versão do prompt da leitura (EXT-06), para cruzar acurácia com mudança de prompt. */
    private String promptVersion;
    private String labName;
    private String rawExtraction;
    /** Quem revisou os valores lidos (sub do token) e quando; nulos até a primeira revisão. */
    private String reviewedBy;
    private LocalDateTime reviewedAt;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
