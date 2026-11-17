package com.safralogic.backend.modules.zarc.domain.dto;

import java.util.Optional;

import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow;

/** O que a tela do ZARC mostra de um talhão: a janela, o perfil aplicado e, havendo safra com plano, o plano avaliado. */
public record FieldPlantingView(FieldPlantingWindow window, AppliedProfile profile, Optional<SeasonPlanView> plan) {
}
