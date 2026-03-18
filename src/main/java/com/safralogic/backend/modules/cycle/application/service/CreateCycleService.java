package com.safralogic.backend.modules.cycle.application.service;

import java.time.LocalDate;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.domain.dto.CreateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleSavePort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class CreateCycleService {

    private final CycleSavePort savePort;
    private final CycleFindPort findPort;
    private final FieldFindPort fieldFindPort;

    public Cycle execute(CreateCycleDomainRequest request) {
        log.info("Iniciando criacao de ciclo: fieldId={}", request.fieldId());

        Field field = fieldFindPort.findById(request.fieldId())
                .orElseThrow(() -> new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND,
                        "Talhão não encontrado", request.fieldId()));

        if (field.getCurrentCrop() == null || field.getCurrentCrop().isBlank()) {
            throw new CycleBusinessException(CycleErrorCode.CYCLE_FIELD_HAS_NO_CROP,
                    "Talhão sem cultura definida: fieldId=" + request.fieldId());
        }

        findPort.findActiveByFieldId(request.fieldId()).ifPresent(active -> {
            throw new CycleBusinessException(CycleErrorCode.CYCLE_ACTIVE_ALREADY_EXISTS,
                    "Já existe ciclo ativo para o talhão: fieldId=" + request.fieldId());
        });

        String name = generateCycleName(field.getCurrentCrop(), request.startDate());

        Cycle newCycle = Cycle.builder()
                .fieldId(request.fieldId())
                .name(name)
                .culture(field.getCurrentCrop())
                .startDate(request.startDate())
                .status(CycleStatus.ACTIVE)
                .build();

        Cycle saved = savePort.save(newCycle);
        log.info("Ciclo criado: id={}, nome='{}', fieldId={}", saved.getId(), saved.getName(), saved.getFieldId());
        return saved;
    }

    private String generateCycleName(String culture, LocalDate startDate) {
        int year = startDate.getYear();
        int baseYear;
        int shortYear;
        if (startDate.getMonthValue() >= 7) {
            baseYear = year;
            shortYear = (year + 1) % 100;
        } else {
            baseYear = year - 1;
            shortYear = year % 100;
        }
        return String.format("Safra %s %d/%02d", culture, baseYear, shortYear);
    }
}
