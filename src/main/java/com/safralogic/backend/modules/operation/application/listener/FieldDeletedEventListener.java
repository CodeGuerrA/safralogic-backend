package com.safralogic.backend.modules.operation.application.listener;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.field.application.event.FieldDeletedEvent;
import com.safralogic.backend.modules.operation.application.service.DeactivateOperationsByFieldIdService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Listener responsável por interceptar o evento de inativação de um talhão
 * e disparar a inativação em cascata das operações vinculadas.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FieldDeletedEventListener {

    private final DeactivateOperationsByFieldIdService deactivateOperationsByFieldIdService;

    @EventListener
    public void onFieldDeleted(FieldDeletedEvent event) {
        log.info("Evento recebido: FieldDeletedEvent para fieldId={}, userId={}", event.fieldId(), event.userId());
        deactivateOperationsByFieldIdService.execute(event.fieldId(), event.userId());
        log.info("Inativacao em cascata das operacoes processada com sucesso para fieldId={}", event.fieldId());
    }
}
