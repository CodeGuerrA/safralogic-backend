package com.safralogic.backend.modules.agrilibrary.application.listener;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.agrilibrary.application.service.DeactivateLibrariesByUserIdService;
import com.safralogic.backend.modules.user.application.event.UserDeletedEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Listener responsável por interceptar o evento de inativação de um usuário
 * e disparar a inativação em cascata das bibliotecas agrícolas vinculadas.
 */
@Slf4j
@Component("agriLibraryUserDeletedEventListener")
@RequiredArgsConstructor
public class UserDeletedEventListener {

    private final DeactivateLibrariesByUserIdService deactivateLibrariesByUserIdService;

    @EventListener
    public void onUserDeleted(UserDeletedEvent event) {
        log.info("Evento recebido: UserDeletedEvent para userId={} (agrilibrary)", event.userId());
        deactivateLibrariesByUserIdService.execute(event.userId());
        log.info("Inativacao em cascata das bibliotecas processada com sucesso para userId={}", event.userId());
    }
}
