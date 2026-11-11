package com.safralogic.backend.modules.visit.domain.entity;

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
    /** Item da biblioteca agrícola (outro módulo): a visita guarda só o que mostra, não a entidade dele. */
    private Long agriLibraryId;
    private String agriLibraryName;
    /** Nome do tipo (PEST, DISEASE ou DEFICIENCY). */
    private String agriLibraryType;
    private SeverityLevel severity;
}
