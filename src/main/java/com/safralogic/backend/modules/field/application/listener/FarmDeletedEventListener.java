package com.safralogic.backend.modules.field.application.listener;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.farm.application.event.FarmDeletedEvent;
import com.safralogic.backend.modules.field.application.service.DeactivateFieldsByFarmIdService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Listener responsável por interceptar o evento de inativação de uma fazenda
 * e disparar a inativação em cascata dos talhões vinculados.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FarmDeletedEventListener {

    private final DeactivateFieldsByFarmIdService deactivateFieldsByFarmIdService;

    @EventListener
    public void onFarmDeleted(FarmDeletedEvent event) {
        log.info("Evento recebido: FarmDeletedEvent para farmId={}, userId={}", event.farmId(), event.userId());
        deactivateFieldsByFarmIdService.execute(event.farmId(), event.userId());
        log.info("Inativacao em cascata dos talhoes processada com sucesso para farmId={}", event.farmId());
    }
}
