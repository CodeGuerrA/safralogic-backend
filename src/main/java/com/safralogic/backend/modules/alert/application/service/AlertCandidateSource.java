package com.safralogic.backend.modules.alert.application.service;

import java.time.LocalDate;
import java.util.function.Consumer;

import com.safralogic.backend.modules.alert.domain.entity.Alert;

/**
 * De onde nascem os alertas: cada fonte conhece uma causa (operação, laudo de solo) e entrega os alertas que
 * valem hoje. Fonte nova entra como bean novo, sem mexer em {@link GenerateAlertsService}.
 *
 * A fonte entrega cada alerta assim que o monta, para quem grava isolar a falha de cada gravação.
 */
public interface AlertCandidateSource {

    /** O nome da fase nos logs e na contagem de falhas: uma fonte que cai não derruba as outras. */
    String phase();

    /** A rotina de hora em hora, para todos os usuários, com o que custa mais (a previsão do clima). */
    void forEachCandidate(LocalDate today, Consumer<Alert> sink);

    /** Na hora em que o usuário abre o sino ou a lista: só o que é barato, só do usuário. */
    void forEachCandidateOf(String userId, LocalDate today, Consumer<Alert> sink);
}
