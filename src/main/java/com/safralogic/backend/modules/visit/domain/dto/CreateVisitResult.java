package com.safralogic.backend.modules.visit.domain.dto;

import com.safralogic.backend.modules.visit.domain.entity.Visit;

/**
 * Resultado da criação de visita. {@code created} é falso quando o envio repetia um
 * clientRequestId já aceito: nada foi criado e {@code visit} é a visita da primeira vez.
 */
public record CreateVisitResult(Visit visit, boolean created) {
}
