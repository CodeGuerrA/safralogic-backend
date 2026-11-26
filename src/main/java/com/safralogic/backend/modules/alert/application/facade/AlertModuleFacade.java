package com.safralogic.backend.modules.alert.application.facade;


import com.safralogic.backend.modules.alert.domain.entity.Alert;

/** Entrada do módulo de alertas para a API. Tudo é do usuário do token; alerta de outro responde 404. */
public interface AlertModuleFacade extends AlertReader {

    Alert markRead(Long alertId, String userId);

    int markAllRead(String userId);
}
