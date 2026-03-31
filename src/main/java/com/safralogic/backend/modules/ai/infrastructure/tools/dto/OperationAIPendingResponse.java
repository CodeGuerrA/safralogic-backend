package com.safralogic.backend.modules.ai.infrastructure.tools.dto;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * DTO específico para a IA listar operações pendentes para rerschedule ou
 * conclusão.
 * Contém o ID necessário para ações subsequentes.
 */
public record OperationAIPendingResponse(
        Long id,
        String type,
        LocalDate date,
        LocalTime time,
        String fieldName) {
}
