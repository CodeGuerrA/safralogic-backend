package com.safralogic.backend.modules.visit.domain.entity;

import com.safralogic.backend.modules.visit.domain.enums.SeverityLevel;

import lombok.*;

/**
 * DOMAIN ENTITY: Item de diagnóstico vinculado ao catálogo AgriLibrary.
 * Representa a relação real com o item da biblioteca agrícola.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VisitDiagnosticItem {
    private Long id;
    private Long agrilibraryId;
    private SeverityLevel nivel;

}
