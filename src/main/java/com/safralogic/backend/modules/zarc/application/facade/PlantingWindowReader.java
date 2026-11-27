package com.safralogic.backend.modules.zarc.application.facade;

import com.safralogic.backend.modules.zarc.domain.dto.PlantingWindowSummary;

/** Papel de quem lê a janela de plantio inteira do talhão (hoje, o assistente); confere o dono do talhão (404 para o de outra conta). */
public interface PlantingWindowReader {

    /** A janela do talhão com o perfil salvo, o solo do laudo e o município da fazenda. Não grava nada. */
    PlantingWindowSummary summarize(Long fieldId, String userId);
}
