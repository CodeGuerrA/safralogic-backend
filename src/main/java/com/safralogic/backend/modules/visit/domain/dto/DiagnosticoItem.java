package com.safralogic.backend.modules.visit.domain.dto;

import com.safralogic.backend.modules.visit.domain.enums.SeverityLevel;

public record DiagnosticoItem(
                Long agrilibraryId,
                String nome,
                String tipo,
                SeverityLevel nivel) {
}
