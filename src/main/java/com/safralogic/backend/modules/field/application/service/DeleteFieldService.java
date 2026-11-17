package com.safralogic.backend.modules.field.application.service;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.cycle.domain.port.ActiveCycleOnFieldExistsPort;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.field.application.event.FieldDeletedEvent;
import com.safralogic.backend.modules.field.application.exception.FieldBusinessException;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldByIdReader;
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

    private final FieldByIdReader fieldReader;
    private final FieldSavePort savePort;
    private final FarmFindPort farmFindPort;
    private final ActiveCycleOnFieldExistsPort cycleFindPort;
    private final ApplicationEventPublisher eventPublisher;

    /** Uma transação só: se a cascata (ouvintes do evento) falhar, a exclusão volta junto. */
    @Transactional
    public void execute(Long id, String userId) {
        log.info("Iniciando soft delete de talhao: id={}, userId={}", id, userId);

        Field field = fieldReader.findById(id)
                .orElseThrow(
                        () -> new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", id));

        farmFindPort.findById(field.getFarmId(), userId)
                .orElseThrow(() -> new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado",
                        id)); // igual ao talhão inexistente: não revela que o id existe em outra conta

        // Depois da posse (quem não é dono recebe 404, nunca 409) e antes de desativar.
        if (cycleFindPort.existsActiveByFieldId(id)) {
            throw new FieldBusinessException(FieldErrorCode.FIELD_HAS_ACTIVE_CYCLE,
                    "Talhão com safra em andamento não pode ser excluído", id);
        }

        field.deactivate();
        savePort.save(field);

        log.info("Publicando FieldDeletedEvent para cascata de operacoes: fieldId={}, userId={}", field.getId(), userId);
        eventPublisher.publishEvent(new FieldDeletedEvent(field.getId(), userId));

        log.info("Talhao desativado com sucesso (incluindo operacoes vinculadas): id={}", id);
    }
}
