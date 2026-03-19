package com.safralogic.backend.modules.visit.domain.dto;

public record DiagnosticoItem(
        Long agrilibraryId,
        String nome,
        String tipo,
        String nivel
) {}
