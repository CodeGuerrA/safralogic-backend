package com.safralogic.backend.modules.producer.application.listener;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.producer.application.service.DeactivateProducersByUserIdService;
import com.safralogic.backend.modules.user.application.event.UserDeletedEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Listener responsável por interceptar o evento de inativação de um usuário
 * e disparar a inativação em cascata dos produtores vinculados.
 */
@Slf4j
@Component("producerUserDeletedEventListener")
@RequiredArgsConstructor
public class UserDeletedEventListener {

    private final DeactivateProducersByUserIdService deactivateProducersByUserIdService;

    @EventListener
    public void onUserDeleted(UserDeletedEvent event) {
        log.info("Evento recebido: UserDeletedEvent para userId={}", event.userId());
        deactivateProducersByUserIdService.execute(event.userId());
        log.info("Inativacao em cascata dos produtores processada com sucesso para userId={}", event.userId());
    }
}
