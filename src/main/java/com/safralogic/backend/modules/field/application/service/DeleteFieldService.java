package com.safralogic.backend.modules.field.application.service;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.field.application.event.FieldDeletedEvent;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.field.domain.port.FieldSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável pelo soft delete de um talhão.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeleteFieldService {

    private final FieldFindPort findPort;
    private final FieldSavePort savePort;
    private final FarmFindPort farmFindPort;
    private final ApplicationEventPublisher eventPublisher;

    /** Uma transação só: se a cascata (ouvintes do evento) falhar, a exclusão volta junto. */
    @Transactional
    public void execute(Long id, String userId) {
        log.info("Iniciando soft delete de talhao: id={}, userId={}", id, userId);

        Field field = findPort.findById(id)
                .orElseThrow(
                        () -> new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", id));

        farmFindPort.findById(field.getFarmId(), userId)
                .orElseThrow(() -> new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada",
                        field.getFarmId()));

        field.deactivate();
        savePort.save(field);

        log.info("Publicando FieldDeletedEvent para cascata de operacoes: fieldId={}, userId={}", field.getId(), userId);
        eventPublisher.publishEvent(new FieldDeletedEvent(field.getId(), userId));

        log.info("Talhao desativado com sucesso (incluindo operacoes vinculadas): id={}", id);
    }
}
