package com.safralogic.backend.modules.alert.domain.port;

import java.util.List;
import java.util.Optional;

import com.safralogic.backend.modules.alert.domain.entity.Alert;

public interface AlertFindPort {

    /** O dono entra na consulta: alerta de outro usuário é indistinguível de um que não existe. */
    Optional<Alert> findByIdAndUserId(Long id, String userId);

    List<Alert> findOpenByUserId(String userId);

    /** Todos os abertos do sistema; só a rotina diária usa. */
    List<Alert> findAllOpen();
}
