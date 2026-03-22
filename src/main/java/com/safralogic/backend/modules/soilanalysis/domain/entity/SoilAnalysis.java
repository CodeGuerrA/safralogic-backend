package com.safralogic.backend.modules.soilanalysis.domain.entity;

import java.time.LocalDateTime;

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
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
