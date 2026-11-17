package com.safralogic.backend.modules.alert.application.service;

import java.time.LocalDate;
import java.util.List;

import com.safralogic.backend.modules.alert.domain.entity.Alert;

/**
 * Quem sabe dizer, para uma causa de alerta (operação, laudo de solo), quais alertas abertos já não valem.
 * Causa nova entra como bean novo, sem mexer em {@link ReconcileAlertsService}.
 */
public interface StaleAlertDetector {

    /** Na leitura: só o que se confere com uma consulta barata por id, sem previsão do clima. */
    List<Long> findStaleOnRead(List<Alert> open, LocalDate today);

    /** Abre uma passada da rotina diária, que pode guardar o que já leu de uma página para a outra. */
    DailyPass beginDailyPass(LocalDate today);

    /** Uma passada da rotina diária sobre os abertos do sistema, página por página. */
    interface DailyPass {

        /** Dentre os abertos da página, os ids dos que já não valem. */
        List<Long> findStale(List<Alert> page);
    }
}
