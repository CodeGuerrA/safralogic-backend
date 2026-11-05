package com.safralogic.backend.modules.soilanalysis.domain.entity;

import java.time.LocalDateTime;
import java.util.UUID;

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

    /** Quem enviou o laudo (sub do token); nulo nos antigos. Dono da chave de idempotência. */
    private String createdBy;

    /** Identificador de envio do app offline (idempotência do upload); nulo no web. */
    private UUID clientRequestId;

    public boolean isFromField(Long fieldId) {
        return this.fieldId != null && this.fieldId.equals(fieldId);
    }
}
