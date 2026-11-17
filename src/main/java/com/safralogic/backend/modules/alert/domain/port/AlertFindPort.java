package com.safralogic.backend.modules.alert.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.alert.domain.entity.Alert;

public interface AlertFindPort extends OpenAlertsReader {

    /** O dono entra na consulta: alerta de outro usuário é indistinguível de um que não existe. */
    Optional<Alert> findByIdAndUserId(Long id, String userId);
}
