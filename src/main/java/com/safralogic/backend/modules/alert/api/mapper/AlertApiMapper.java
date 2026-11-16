package com.safralogic.backend.modules.alert.api.mapper;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.alert.api.dto.response.AlertResponse;
import com.safralogic.backend.modules.alert.domain.entity.Alert;

import lombok.RequiredArgsConstructor;

/**
 * Monta a resposta com os dias de atraso e a gravidade calculados HOJE a partir da data da operação: o
 * que o alerta gravou no dia da criação ("1 dia") envelhece, e o sino mostraria um número parado.
 * Manual (sem MapStruct) porque depende do relógio.
 */
@Component
@RequiredArgsConstructor
public class AlertApiMapper {

    private final Clock clock;

    public AlertResponse toResponse(Alert alert) {
        LocalDate today = LocalDate.now(clock);
        return new AlertResponse(
                alert.getId(),
                alert.getType(),
                alert.severityAt(today),
                alert.getMessage(),
                alert.getFarmId(),
                alert.getFarmName(),
                alert.getFieldId(),
                alert.getFieldName(),
                alert.getOperationId(),
                alert.getReferenceDate(),
                alert.daysLateAt(today),
                !alert.isUnread(),
                !alert.isOpen(),
                alert.getReadAt(),
                alert.getResolvedAt(),
                alert.getCreatedAt());
    }
}
