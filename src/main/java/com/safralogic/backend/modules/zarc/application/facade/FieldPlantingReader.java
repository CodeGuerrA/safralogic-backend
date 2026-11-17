package com.safralogic.backend.modules.zarc.application.facade;

import java.time.LocalDate;

import com.safralogic.backend.modules.zarc.domain.dto.FieldPlantingView;
import com.safralogic.backend.modules.zarc.domain.dto.PlantingEvaluation;
import com.safralogic.backend.modules.zarc.domain.model.PlantingManagement;
import com.safralogic.backend.modules.zarc.domain.model.SoilGroup;

/** Papel de quem lê a janela de plantio de um talhão (hoje, o controlador da tela); confere o dono do talhão (404). */
public interface FieldPlantingReader {

    /**
     * A janela com o perfil aplicado e o plano da safra em andamento. Solo, manejo e NM nulos valem o que o perfil
     * salvo do talhão diz; informados, são uma simulação da tela.
     */
    FieldPlantingView view(Long fieldId, String userId, SoilGroup informedSoil, PlantingManagement management,
            Integer managementLevel);

    /** O veredito do ZARC sobre a data, na janela salva do talhão e no grupo de cultivar pedido. Não grava nada. */
    PlantingEvaluation evaluate(Long fieldId, String userId, LocalDate date, int cultivarCycleCode);
}
