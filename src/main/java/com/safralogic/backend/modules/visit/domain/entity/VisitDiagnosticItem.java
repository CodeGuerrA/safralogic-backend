package com.safralogic.backend.modules.visit.domain.entity;

import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.visit.domain.enums.SeverityLevel;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VisitDiagnosticItem {

    private Long id;
    private AgriculturalLibrary agriLibrary;
    private SeverityLevel nivel;
}
