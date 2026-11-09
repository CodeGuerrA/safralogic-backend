package com.safralogic.backend.modules.cycle.application.listener;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.cycle.application.service.CloseActiveCycleByFieldIdService;
import com.safralogic.backend.modules.field.application.event.FieldDeletedEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Ao excluir um talhão, encerra a safra em andamento dele.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CloseCyclesOnFieldDeletedListener {

    private final CloseActiveCycleByFieldIdService closeActiveCycleByFieldIdService;

    @EventListener
    public void onFieldDeleted(FieldDeletedEvent event) {
        log.info("Evento recebido: FieldDeletedEvent para fieldId={}, userId={}", event.fieldId(), event.userId());
        closeActiveCycleByFieldIdService.execute(event.fieldId());
    }
}
