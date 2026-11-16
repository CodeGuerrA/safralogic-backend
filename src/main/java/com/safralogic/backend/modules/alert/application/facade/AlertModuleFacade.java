package com.safralogic.backend.modules.alert.application.facade;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.alert.domain.entity.Alert;

/** Entrada do módulo de alertas para a API. Tudo é do usuário do token; alerta de outro responde 404. */
public interface AlertModuleFacade {

    Page<Alert> list(String userId, boolean includeResolved, Pageable pageable);

    long countUnread(String userId);

    Alert markRead(Long alertId, String userId);

    int markAllRead(String userId);
}
